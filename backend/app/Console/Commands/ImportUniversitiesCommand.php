<?php

namespace App\Console\Commands;

use App\Services\Catalog\InvalidWorkbookException;
use App\Services\Catalog\UniversityCatalogImporter;
use App\Services\Catalog\UniversityImportOptions;
use App\Services\Catalog\UniversityImportResult;
use Illuminate\Console\Command;

class ImportUniversitiesCommand extends Command
{
    protected $signature = 'catalog:import-universities
        {file : Path ke file XLSX atau CSV direktori perguruan tinggi}
        {--accreditation= : Path opsional ke file XLSX atau CSV status akreditasi untuk digabungkan berdasarkan kode sumber}
        {--sheet= : Nama worksheet spesifik (default: sheet pertama)}
        {--source-system=pddikti : Identitas sistem sumber}
        {--dataset=Data Perguruan Tinggi Tahun 2025 : Judul/versi dataset utama}
        {--academic-year=2024 : Tahun akademik yang dijelaskan dataset utama}
        {--published-at=2026-04-13 : Tanggal publikasi dataset utama (YYYY-MM-DD)}
        {--source-url=https://data.kemdiktisaintek.go.id/dataset/perguruan-tinggi : URL halaman dataset utama}
        {--accreditation-dataset=Data Jumlah Perguruan Tinggi dan Status Akreditasi Pada Tahun 2025 : Judul dataset akreditasi}
        {--accreditation-academic-year=2025 : Tahun data akreditasi}
        {--accreditation-published-at=2026-07-21 : Tanggal publikasi dataset akreditasi (YYYY-MM-DD)}
        {--accreditation-url=https://data.kemdiktisaintek.go.id/dataset/data-jumlah-perguruan-tinggi-dan-status-akreditasi-pada-tahun-2025 : URL halaman dataset akreditasi}
        {--dry-run : Simulasikan import tanpa mengubah database}';

    protected $description = 'Import katalog perguruan tinggi dari file XLSX/CSV resmi secara idempotent';

    public function handle(UniversityCatalogImporter $importer): int
    {
        $file = (string) $this->argument('file');
        $dryRun = (bool) $this->option('dry-run');
        $sourceSystem = (string) $this->option('source-system');
        $sheet = $this->option('sheet') !== null ? (string) $this->option('sheet') : null;

        $directoryOptions = new UniversityImportOptions(
            sourceSystem: $sourceSystem,
            sourceDataset: (string) $this->option('dataset'),
            sourceAcademicYear: $this->nullableOption('academic-year'),
            sourcePublishedAt: $this->nullableOption('published-at'),
            sourceUrl: $this->nullableOption('source-url'),
            dryRun: $dryRun,
            sheetName: $sheet,
        );

        try {
            $directoryResult = $importer->importDirectory($file, $directoryOptions);
        } catch (InvalidWorkbookException $e) {
            $this->error($e->getMessage());

            return self::FAILURE;
        }

        $this->renderSummary('Direktori Utama', $directoryResult);

        $accreditationFile = $this->nullableOption('accreditation');
        if ($accreditationFile !== null) {
            if ($dryRun && $directoryResult->inserted > 0) {
                $this->warn(
                    'Catatan dry-run: baris baru dari direktori utama belum ditulis ke database, sehingga pencocokan akreditasi di bawah ini hanya melihat data yang sudah ada di database saat ini.'
                );
            }

            $accreditationOptions = new UniversityImportOptions(
                sourceSystem: $sourceSystem,
                sourceDataset: (string) $this->option('accreditation-dataset'),
                sourceAcademicYear: $this->nullableOption('accreditation-academic-year'),
                sourcePublishedAt: $this->nullableOption('accreditation-published-at'),
                sourceUrl: $this->nullableOption('accreditation-url'),
                dryRun: $dryRun,
                sheetName: null,
            );

            try {
                $accreditationResult = $importer->importAccreditation($accreditationFile, $accreditationOptions);
            } catch (InvalidWorkbookException $e) {
                $this->error($e->getMessage());

                return self::FAILURE;
            }

            $this->renderSummary('Suplemen Akreditasi', $accreditationResult);
        }

        return self::SUCCESS;
    }

    private function renderSummary(string $label, UniversityImportResult $result): void
    {
        $modeBadge = $result->dryRun ? 'DRY-RUN' : 'LIVE';
        $this->info("[{$modeBadge}] {$label} (sheet: {$result->sheetName})");

        $this->table(
            ['Metrik', 'Jumlah'],
            [
                ['Total baris data', $result->totalRows],
                ['Inserted', $result->inserted],
                ['Updated', $result->updated],
                ['Unchanged', $result->unchanged],
                ['Skipped', $result->skipped],
                ['Duplicate in file', $result->duplicateCount],
                ['Conflict', $result->conflictCount],
                ['Invalid', $result->invalidCount],
                ['Missing code', $result->missingCodeCount],
            ]
        );

        $mappedText = collect($result->mappedColumns)
            ->map(fn (string $source, string $target) => "{$target} <= {$source}")
            ->implode(', ');
        $this->line('Kolom dipetakan: '.($mappedText !== '' ? $mappedText : '-'));

        $unmappedText = $result->unmappedColumns !== []
            ? implode(', ', $result->unmappedColumns)
            : '-';
        $this->line("Kolom ekstra/tak dipetakan (disimpan di source_metadata): {$unmappedText}");

        if ($result->issues !== []) {
            $this->warn('Temuan untuk ditinjau (maks 20 ditampilkan):');
            foreach (array_slice($result->issues, 0, 20) as $issue) {
                $code = $issue['code'] ?? '-';
                $this->line("  - Baris {$issue['row']} [{$issue['type']}] (kode: {$code}): {$issue['message']}");
            }
            if (count($result->issues) > 20) {
                $remaining = count($result->issues) - 20;
                $this->line("  ... dan {$remaining} temuan lainnya.");
            }
        }
    }

    private function nullableOption(string $name): ?string
    {
        $value = $this->option($name);
        if ($value === null) {
            return null;
        }
        $trimmed = trim((string) $value);

        return $trimmed === '' ? null : $trimmed;
    }
}
