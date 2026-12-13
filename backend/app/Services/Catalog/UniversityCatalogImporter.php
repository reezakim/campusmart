<?php

namespace App\Services\Catalog;

use App\Models\University;
use Illuminate\Support\Carbon;
use Illuminate\Support\Facades\DB;

class UniversityCatalogImporter
{
    /** @var array<string, list<string>> */
    private const COLUMN_ALIASES = [
        'source_code' => ['source_code', 'kode_pt', 'kode_instansi', 'npsn'],
        'npsn' => ['npsn'],
        'name' => ['nama_pt', 'nama_instansi', 'name'],
        'institution_type' => ['nm_bp', 'bentuk_pt', 'institution_type'],
        'institution_group' => ['kelompok', 'institution_group'],
        'institution_group_code' => ['kelompok_1', 'institution_group_code'],
        'province' => ['provinsi_pt', 'provinsi', 'province'],
        'regency' => ['kabupaten_pt', 'kab_kota_pt', 'kabupaten', 'kota', 'regency'],
        'accreditation_status' => ['akred_pt', 'akreditasi', 'status_akreditasi', 'accreditation_status'],
    ];

    public function __construct(
        private readonly SpreadsheetReader $reader,
    ) {}

    public function importDirectory(string $path, UniversityImportOptions $options): UniversityImportResult
    {
        $sheet = $this->reader->read($path, $options->sheetName);
        [$mapped, $unmapped] = $this->mapColumns($sheet->headers);

        if (! isset($mapped['source_code']) || ! isset($mapped['name'])) {
            throw new InvalidWorkbookException(
                'Header workbook direktori wajib memuat kolom kode (npsn/kode_pt/kode_instansi) dan nama (nama_pt/nama_instansi).'
            );
        }

        $now = Carbon::now();
        $inserted = 0;
        $updated = 0;
        $unchanged = 0;
        $skipped = 0;
        $duplicateCount = 0;
        $conflictCount = 0;
        $invalidCount = 0;
        $missingCodeCount = 0;
        $issues = [];

        /** @var array<string, string> $seenCodes code => name */
        $seenCodes = [];

        $existingByCode = University::query()
            ->where('source_system', $options->sourceSystem)
            ->get()
            ->keyBy('source_code');

        $runner = function () use (
            $sheet,
            $mapped,
            $unmapped,
            $options,
            $now,
            $existingByCode,
            &$inserted,
            &$updated,
            &$unchanged,
            &$skipped,
            &$duplicateCount,
            &$conflictCount,
            &$invalidCount,
            &$missingCodeCount,
            &$issues,
            &$seenCodes,
        ): void {
            foreach ($sheet->rows as $row) {
                $rowNumber = $row['row_number'];
                $values = $row['values'];

                if ($this->isCompletelyBlank($values)) {
                    $skipped++;

                    continue;
                }

                $sourceCode = $this->cleanString($values[$mapped['source_code']] ?? null);
                $name = $this->cleanString($values[$mapped['name']] ?? null);

                if ($sourceCode === null) {
                    $missingCodeCount++;
                    $invalidCount++;
                    $skipped++;
                    $issues[] = [
                        'row' => $rowNumber,
                        'type' => 'missing_code',
                        'code' => null,
                        'message' => 'Kode institusi kosong; baris dilewati untuk ditinjau manual.',
                    ];

                    continue;
                }

                if ($name === null) {
                    $invalidCount++;
                    $skipped++;
                    $issues[] = [
                        'row' => $rowNumber,
                        'type' => 'missing_name',
                        'code' => $sourceCode,
                        'message' => 'Nama perguruan tinggi kosong; baris dilewati.',
                    ];

                    continue;
                }

                if (isset($seenCodes[$sourceCode])) {
                    $duplicateCount++;
                    $skipped++;
                    $isConflict = $seenCodes[$sourceCode] !== $name;
                    if ($isConflict) {
                        $conflictCount++;
                    }
                    $issues[] = [
                        'row' => $rowNumber,
                        'type' => $isConflict ? 'duplicate_conflict' : 'duplicate_in_file',
                        'code' => $sourceCode,
                        'message' => $isConflict
                            ? "Kode duplikat dengan nama berbeda ('{$seenCodes[$sourceCode]}' vs '{$name}')."
                            : "Kode duplikat di dalam file untuk '{$name}'.",
                    ];

                    continue;
                }

                $seenCodes[$sourceCode] = $name;

                $npsn = isset($mapped['npsn'])
                    ? $this->cleanString($values[$mapped['npsn']] ?? null)
                    : null;

                $extraColumns = [];
                foreach ($unmapped as $col) {
                    $cleanExtra = $this->cleanString($values[$col] ?? null);
                    if ($cleanExtra !== null) {
                        $extraColumns[$col] = $cleanExtra;
                    }
                }

                /** @var University|null $existing */
                $existing = $existingByCode->get($sourceCode);

                $existingMetadata = is_array($existing?->source_metadata) ? $existing->source_metadata : [];
                $metadata = [
                    'sheet' => $sheet->sheetName,
                    'extra_columns' => $extraColumns,
                ];
                if (isset($existingMetadata['accreditation_source'])) {
                    $metadata['accreditation_source'] = $existingMetadata['accreditation_source'];
                }

                $accreditation = isset($mapped['accreditation_status'])
                    ? $this->cleanString($values[$mapped['accreditation_status']] ?? null)
                    : $existing?->accreditation_status;

                $payload = [
                    'source_system' => $options->sourceSystem,
                    'source_code' => $sourceCode,
                    'npsn' => $npsn,
                    'name' => $name,
                    'normalized_name' => University::normalizeName($name),
                    'institution_type' => isset($mapped['institution_type']) ? $this->cleanString($values[$mapped['institution_type']] ?? null) : $existing?->institution_type,
                    'institution_group' => isset($mapped['institution_group']) ? $this->cleanString($values[$mapped['institution_group']] ?? null) : $existing?->institution_group,
                    'institution_group_code' => isset($mapped['institution_group_code']) ? $this->cleanString($values[$mapped['institution_group_code']] ?? null) : $existing?->institution_group_code,
                    'province' => isset($mapped['province']) ? $this->cleanString($values[$mapped['province']] ?? null) : $existing?->province,
                    'regency' => isset($mapped['regency']) ? $this->cleanString($values[$mapped['regency']] ?? null) : $existing?->regency,
                    'accreditation_status' => $accreditation,
                    'source_dataset' => $options->sourceDataset,
                    'source_academic_year' => $options->sourceAcademicYear,
                    'source_published_at' => $options->sourcePublishedAt,
                    'source_url' => $options->sourceUrl,
                    'source_metadata' => $metadata,
                ];

                if ($existing === null) {
                    if (! $options->dryRun) {
                        $created = University::create($payload + ['last_imported_at' => $now]);
                        $existingByCode->put($sourceCode, $created);
                    }
                    $inserted++;

                    continue;
                }

                if ($this->hasChanges($existing, $payload)) {
                    if (! $options->dryRun) {
                        $existing->fill($payload + ['last_imported_at' => $now])->save();
                    }
                    $updated++;
                } else {
                    $unchanged++;
                }
            }
        };

        if ($options->dryRun) {
            $runner();
        } else {
            DB::transaction($runner);
        }

        return new UniversityImportResult(
            mode: 'directory',
            sheetName: $sheet->sheetName,
            dryRun: $options->dryRun,
            totalRows: count($sheet->rows),
            inserted: $inserted,
            updated: $updated,
            unchanged: $unchanged,
            skipped: $skipped,
            duplicateCount: $duplicateCount,
            conflictCount: $conflictCount,
            invalidCount: $invalidCount,
            missingCodeCount: $missingCodeCount,
            mappedColumns: $mapped,
            unmappedColumns: $unmapped,
            issues: $issues,
        );
    }

    public function importAccreditation(string $path, UniversityImportOptions $options): UniversityImportResult
    {
        $sheet = $this->reader->read($path, $options->sheetName);
        [$mapped, $unmapped] = $this->mapColumns($sheet->headers);

        if (! isset($mapped['source_code']) || ! isset($mapped['accreditation_status'])) {
            throw new InvalidWorkbookException(
                'Header workbook akreditasi wajib memuat kolom kode (npsn/kode_pt) dan akreditasi (akred_pt/akreditasi).'
            );
        }

        $now = Carbon::now();
        $updated = 0;
        $unchanged = 0;
        $skipped = 0;
        $duplicateCount = 0;
        $conflictCount = 0;
        $invalidCount = 0;
        $missingCodeCount = 0;
        $issues = [];

        /** @var array<string, ?string> $seenCodes code => accreditation */
        $seenCodes = [];

        $existingByCode = University::query()
            ->where('source_system', $options->sourceSystem)
            ->get()
            ->keyBy('source_code');

        $runner = function () use (
            $sheet,
            $mapped,
            $unmapped,
            $options,
            $now,
            $existingByCode,
            &$updated,
            &$unchanged,
            &$skipped,
            &$duplicateCount,
            &$conflictCount,
            &$invalidCount,
            &$missingCodeCount,
            &$issues,
            &$seenCodes,
        ): void {
            foreach ($sheet->rows as $row) {
                $rowNumber = $row['row_number'];
                $values = $row['values'];

                if ($this->isCompletelyBlank($values)) {
                    $skipped++;

                    continue;
                }

                $sourceCode = $this->cleanString($values[$mapped['source_code']] ?? null);
                $accreditation = $this->cleanString($values[$mapped['accreditation_status']] ?? null);

                if ($sourceCode === null) {
                    $missingCodeCount++;
                    $invalidCount++;
                    $skipped++;
                    $issues[] = [
                        'row' => $rowNumber,
                        'type' => 'missing_code',
                        'code' => null,
                        'message' => 'Kode institusi kosong pada file akreditasi; dilewati.',
                    ];

                    continue;
                }

                if ($accreditation === null) {
                    $invalidCount++;
                    $skipped++;
                    $issues[] = [
                        'row' => $rowNumber,
                        'type' => 'missing_accreditation',
                        'code' => $sourceCode,
                        'message' => 'Status akreditasi kosong; baris dilewati.',
                    ];

                    continue;
                }

                if (array_key_exists($sourceCode, $seenCodes)) {
                    $duplicateCount++;
                    $skipped++;
                    $isConflict = $seenCodes[$sourceCode] !== $accreditation;
                    if ($isConflict) {
                        $conflictCount++;
                    }
                    $issues[] = [
                        'row' => $rowNumber,
                        'type' => $isConflict ? 'duplicate_conflict' : 'duplicate_in_file',
                        'code' => $sourceCode,
                        'message' => $isConflict
                            ? "Kode akreditasi duplikat dengan status berbeda ('{$seenCodes[$sourceCode]}' vs '{$accreditation}')."
                            : 'Kode akreditasi duplikat di dalam file.',
                    ];

                    continue;
                }

                $seenCodes[$sourceCode] = $accreditation;

                /** @var University|null $existing */
                $existing = $existingByCode->get($sourceCode);
                if ($existing === null) {
                    $skipped++;
                    $issues[] = [
                        'row' => $rowNumber,
                        'type' => 'unmatched_code',
                        'code' => $sourceCode,
                        'message' => 'Kode tidak ditemukan di master universitas; tidak digabungkan berdasarkan nama.',
                    ];

                    continue;
                }

                $extraColumns = [];
                foreach ($unmapped as $col) {
                    $cleanExtra = $this->cleanString($values[$col] ?? null);
                    if ($cleanExtra !== null) {
                        $extraColumns[$col] = $cleanExtra;
                    }
                }

                $metadata = is_array($existing->source_metadata) ? $existing->source_metadata : [];
                $accreditationSource = [
                    'dataset' => $options->sourceDataset,
                    'academic_year' => $options->sourceAcademicYear,
                    'published_at' => $options->sourcePublishedAt,
                    'source_url' => $options->sourceUrl,
                    'sheet' => $sheet->sheetName,
                ];
                if ($extraColumns !== []) {
                    $accreditationSource['extra_columns'] = $extraColumns;
                }
                $metadata['accreditation_source'] = $accreditationSource;

                $province = $existing->province ?? (isset($mapped['province']) ? $this->cleanString($values[$mapped['province']] ?? null) : null);
                $regency = $existing->regency ?? (isset($mapped['regency']) ? $this->cleanString($values[$mapped['regency']] ?? null) : null);

                $changed = $existing->accreditation_status !== $accreditation
                    || $existing->province !== $province
                    || $existing->regency !== $regency
                    || ($existing->source_metadata ?? []) !== $metadata;

                if ($changed) {
                    if (! $options->dryRun) {
                        $existing->fill([
                            'accreditation_status' => $accreditation,
                            'province' => $province,
                            'regency' => $regency,
                            'source_metadata' => $metadata,
                            'last_imported_at' => $now,
                        ])->save();
                    }
                    $updated++;
                } else {
                    $unchanged++;
                }
            }
        };

        if ($options->dryRun) {
            $runner();
        } else {
            DB::transaction($runner);
        }

        return new UniversityImportResult(
            mode: 'accreditation',
            sheetName: $sheet->sheetName,
            dryRun: $options->dryRun,
            totalRows: count($sheet->rows),
            inserted: 0,
            updated: $updated,
            unchanged: $unchanged,
            skipped: $skipped,
            duplicateCount: $duplicateCount,
            conflictCount: $conflictCount,
            invalidCount: $invalidCount,
            missingCodeCount: $missingCodeCount,
            mappedColumns: $mapped,
            unmappedColumns: $unmapped,
            issues: $issues,
        );
    }

    /**
     * @param  list<string>  $headers
     * @return array{0: array<string, string>, 1: list<string>}
     */
    private function mapColumns(array $headers): array
    {
        $byLower = [];
        foreach ($headers as $header) {
            $lower = strtolower(trim($header));
            if ($lower !== '' && ! isset($byLower[$lower])) {
                $byLower[$lower] = $header;
            }
        }

        $mapped = [];
        $usedHeaders = [];

        foreach (self::COLUMN_ALIASES as $target => $aliases) {
            foreach ($aliases as $alias) {
                if (isset($byLower[$alias])) {
                    $mapped[$target] = $byLower[$alias];
                    $usedHeaders[$byLower[$alias]] = true;
                    break;
                }
            }
        }

        $unmapped = [];
        foreach ($headers as $header) {
            if (! isset($usedHeaders[$header])) {
                $unmapped[] = $header;
            }
        }

        return [$mapped, $unmapped];
    }

    /** @param array<string, ?string> $values */
    private function isCompletelyBlank(array $values): bool
    {
        foreach ($values as $value) {
            if ($this->cleanString($value) !== null) {
                return false;
            }
        }

        return true;
    }

    private function cleanString(?string $value): ?string
    {
        if ($value === null) {
            return null;
        }

        $trimmed = trim($value);

        return $trimmed === '' ? null : $trimmed;
    }

    /** @param array<string, mixed> $payload */
    private function hasChanges(University $existing, array $payload): bool
    {
        $fields = [
            'npsn',
            'name',
            'normalized_name',
            'institution_type',
            'institution_group',
            'institution_group_code',
            'province',
            'regency',
            'accreditation_status',
            'source_dataset',
            'source_academic_year',
            'source_url',
        ];

        foreach ($fields as $field) {
            if ($existing->getAttribute($field) !== $payload[$field]) {
                return true;
            }
        }

        $existingDate = $existing->source_published_at?->format('Y-m-d');
        if ($existingDate !== $payload['source_published_at']) {
            return true;
        }

        return ($existing->source_metadata ?? []) !== ($payload['source_metadata'] ?? []);
    }
}
