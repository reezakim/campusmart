<?php

namespace App\Services\Catalog;

use SimpleXMLElement;
use ZipArchive;

class SpreadsheetReader
{
    private const MAIN_NS = 'http://schemas.openxmlformats.org/spreadsheetml/2006/main';

    private const REL_NS = 'http://schemas.openxmlformats.org/officeDocument/2006/relationships';

    public function read(string $path, ?string $sheetName = null): WorkbookSheet
    {
        if (! is_file($path) || ! is_readable($path)) {
            throw new InvalidWorkbookException("File dataset tidak ditemukan atau tidak bisa dibaca: {$path}");
        }

        $ext = strtolower(pathinfo($path, PATHINFO_EXTENSION));

        return match ($ext) {
            'xlsx' => $this->readXlsx($path, $sheetName),
            'csv' => $this->readCsv($path),
            default => throw new InvalidWorkbookException("Format file tidak didukung (.{$ext}). Gunakan .xlsx atau .csv."),
        };
    }

    private function readXlsx(string $path, ?string $preferredSheet): WorkbookSheet
    {
        $zip = new ZipArchive;
        if ($zip->open($path) !== true) {
            throw new InvalidWorkbookException('File XLSX rusak atau bukan arsip XLSX yang valid.');
        }

        try {
            $workbookXml = $this->readZipEntry($zip, 'xl/workbook.xml');
            $relsXml = $this->readZipEntry($zip, 'xl/_rels/workbook.xml.rels');

            $workbook = $this->parseXml($workbookXml, 'xl/workbook.xml');
            $rels = $this->parseXml($relsXml, 'xl/_rels/workbook.xml.rels');

            $relMap = [];
            foreach ($rels->children() as $rel) {
                $attrs = $rel->attributes();
                $id = $attrs !== null ? (string) ($attrs['Id'] ?? '') : '';
                $target = $attrs !== null ? (string) ($attrs['Target'] ?? '') : '';
                if ($id !== '' && $target !== '') {
                    $relMap[$id] = $target;
                }
            }

            $workbook->registerXPathNamespace('m', self::MAIN_NS);
            $sheets = $workbook->xpath('//m:sheets/m:sheet') ?: [];
            if ($sheets === []) {
                throw new InvalidWorkbookException('Workbook XLSX tidak memiliki worksheet.');
            }

            $selected = null;
            foreach ($sheets as $sheet) {
                $sheetAttrs = $sheet->attributes();
                $name = $sheetAttrs !== null ? (string) ($sheetAttrs['name'] ?? '') : '';
                if ($preferredSheet === null || $name === $preferredSheet) {
                    $selected = $sheet;
                    break;
                }
            }

            if ($selected === null) {
                throw new InvalidWorkbookException("Worksheet '{$preferredSheet}' tidak ditemukan di workbook.");
            }

            $selectedAttrs = $selected->attributes();
            $resolvedSheetName = $selectedAttrs !== null ? (string) ($selectedAttrs['name'] ?? '') : '';
            $relAttrs = $selected->attributes(self::REL_NS);
            $relId = $relAttrs !== null ? (string) $relAttrs['id'] : '';
            $target = $relMap[$relId] ?? null;

            if ($target === null) {
                throw new InvalidWorkbookException("Relasi worksheet '{$resolvedSheetName}' tidak valid.");
            }

            $sheetEntry = ltrim($target, '/');
            if (! str_starts_with($sheetEntry, 'xl/')) {
                $sheetEntry = 'xl/'.$sheetEntry;
            }

            $sharedStrings = $this->parseSharedStrings($zip);
            $sheetXml = $this->readZipEntry($zip, $sheetEntry);
            $sheetRoot = $this->parseXml($sheetXml, $sheetEntry);

            $rawRows = [];
            $sheetData = $sheetRoot->children(self::MAIN_NS)->sheetData ?? null;
            if ($sheetData === null) {
                throw new InvalidWorkbookException("Worksheet '{$resolvedSheetName}' tidak memiliki sheetData.");
            }

            $fallbackRowNum = 0;
            foreach ($sheetData->children(self::MAIN_NS)->row as $rowNode) {
                $fallbackRowNum++;
                $rowAttrs = $rowNode->attributes();
                $rowNumber = $rowAttrs !== null && isset($rowAttrs['r']) ? (int) $rowAttrs['r'] : $fallbackRowNum;
                $cells = [];
                $colCursor = 0;

                foreach ($rowNode->children(self::MAIN_NS)->c as $cellNode) {
                    $cellAttrs = $cellNode->attributes();
                    $ref = $cellAttrs !== null ? (string) ($cellAttrs['r'] ?? '') : '';
                    $colIndex = $ref !== '' ? $this->columnRefToIndex($ref) : $colCursor;
                    $colCursor = $colIndex + 1;

                    $type = $cellAttrs !== null ? (string) ($cellAttrs['t'] ?? '') : '';
                    $value = $this->extractCellValue($cellNode, $type, $sharedStrings);
                    if ($value !== null) {
                        $cells[$colIndex] = $value;
                    }
                }

                if ($cells !== []) {
                    $rawRows[] = ['row_number' => $rowNumber, 'cells' => $cells];
                }
            }

            return $this->buildWorkbookSheet($resolvedSheetName, $rawRows);
        } finally {
            $zip->close();
        }
    }

    private function readCsv(string $path): WorkbookSheet
    {
        $handle = fopen($path, 'rb');
        if ($handle === false) {
            throw new InvalidWorkbookException("File CSV tidak bisa dibuka: {$path}");
        }

        try {
            $firstLine = fgets($handle);
            if ($firstLine === false) {
                throw new InvalidWorkbookException('File CSV kosong.');
            }

            $delimiter = substr_count($firstLine, ';') > substr_count($firstLine, ',') ? ';' : ',';
            rewind($handle);

            $rawRows = [];
            $rowNumber = 0;
            while (($data = fgetcsv($handle, 0, $delimiter, '"', '\\')) !== false) {
                $rowNumber++;
                if ($rowNumber === 1 && isset($data[0])) {
                    $data[0] = preg_replace('/^\xEF\xBB\xBF/', '', $data[0]) ?? $data[0];
                }

                $cells = [];
                foreach ($data as $index => $cell) {
                    if ($cell !== null && $cell !== '') {
                        $cells[$index] = (string) $cell;
                    }
                }

                if ($cells !== []) {
                    $rawRows[] = ['row_number' => $rowNumber, 'cells' => $cells];
                }
            }

            return $this->buildWorkbookSheet('csv', $rawRows);
        } finally {
            fclose($handle);
        }
    }

    /**
     * @param  list<array{row_number: int, cells: array<int, string>}>  $rawRows
     */
    private function buildWorkbookSheet(string $sheetName, array $rawRows): WorkbookSheet
    {
        if ($rawRows === []) {
            throw new InvalidWorkbookException("Worksheet '{$sheetName}' kosong dan tidak memiliki baris header.");
        }

        $headerRow = array_shift($rawRows);
        $maxCol = max(array_keys($headerRow['cells']));
        $headers = [];
        $headerIndexes = [];

        for ($i = 0; $i <= $maxCol; $i++) {
            $name = trim($headerRow['cells'][$i] ?? '');
            if ($name !== '') {
                $headers[] = $name;
                $headerIndexes[$i] = $name;
            }
        }

        if ($headers === []) {
            throw new InvalidWorkbookException("Baris header pada worksheet '{$sheetName}' kosong.");
        }

        $rows = [];
        foreach ($rawRows as $rawRow) {
            $values = [];
            foreach ($headerIndexes as $index => $headerName) {
                $values[$headerName] = $rawRow['cells'][$index] ?? null;
            }

            $rows[] = [
                'row_number' => $rawRow['row_number'],
                'values' => $values,
            ];
        }

        return new WorkbookSheet($sheetName, $headers, $rows);
    }

    /** @return list<string> */
    private function parseSharedStrings(ZipArchive $zip): array
    {
        $content = $zip->getFromName('xl/sharedStrings.xml');
        if ($content === false) {
            return [];
        }

        $xml = $this->parseXml($content, 'xl/sharedStrings.xml');
        $strings = [];

        foreach ($xml->children(self::MAIN_NS)->si as $si) {
            $siChildren = $si->children(self::MAIN_NS);
            $text = '';
            if (isset($siChildren->t)) {
                $text = (string) $siChildren->t;
            } else {
                foreach ($siChildren->r as $run) {
                    $runChildren = $run->children(self::MAIN_NS);
                    $text .= (string) ($runChildren->t ?? '');
                }
            }
            $strings[] = $text;
        }

        return $strings;
    }

    /** @param list<string> $sharedStrings */
    private function extractCellValue(SimpleXMLElement $cell, string $type, array $sharedStrings): ?string
    {
        $children = $cell->children(self::MAIN_NS);

        if ($type === 's') {
            $idx = isset($children->v) ? (int) (string) $children->v : -1;

            return $sharedStrings[$idx] ?? null;
        }

        if ($type === 'inlineStr') {
            $inline = $children->is ?? null;
            if ($inline === null) {
                return null;
            }
            $inlineChildren = $inline->children(self::MAIN_NS);
            if (isset($inlineChildren->t)) {
                return (string) $inlineChildren->t;
            }
            $text = '';
            foreach ($inlineChildren->r as $run) {
                $runChildren = $run->children(self::MAIN_NS);
                $text .= (string) ($runChildren->t ?? '');
            }

            return $text;
        }

        if (isset($children->v)) {
            return (string) $children->v;
        }

        return null;
    }

    private function columnRefToIndex(string $ref): int
    {
        $letters = preg_replace('/[^A-Za-z]/', '', $ref) ?? '';
        $index = 0;
        $length = strlen($letters);
        for ($i = 0; $i < $length; $i++) {
            $index = ($index * 26) + (ord(strtoupper($letters[$i])) - ord('A') + 1);
        }

        return max(0, $index - 1);
    }

    private function readZipEntry(ZipArchive $zip, string $entry): string
    {
        $content = $zip->getFromName($entry);
        if ($content === false) {
            throw new InvalidWorkbookException("Komponen wajib '{$entry}' tidak ditemukan dalam file XLSX.");
        }

        return $content;
    }

    private function parseXml(string $xml, string $label): SimpleXMLElement
    {
        $prev = libxml_use_internal_errors(true);
        $element = simplexml_load_string($xml);
        $errors = libxml_get_errors();
        libxml_clear_errors();
        libxml_use_internal_errors($prev);

        if ($element === false) {
            $detail = $errors !== [] ? trim($errors[0]->message) : 'XML tidak valid';
            throw new InvalidWorkbookException("Gagal membaca XML ({$label}): {$detail}");
        }

        return $element;
    }
}
