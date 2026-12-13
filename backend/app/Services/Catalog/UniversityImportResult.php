<?php

namespace App\Services\Catalog;

readonly class UniversityImportResult
{
    /**
     * @param  array<string, string>  $mappedColumns
     * @param  list<string>  $unmappedColumns
     * @param  list<array{row: int, type: string, code: ?string, message: string}>  $issues
     */
    public function __construct(
        public string $mode,
        public string $sheetName,
        public bool $dryRun,
        public int $totalRows,
        public int $inserted,
        public int $updated,
        public int $unchanged,
        public int $skipped,
        public int $duplicateCount,
        public int $conflictCount,
        public int $invalidCount,
        public int $missingCodeCount,
        public array $mappedColumns,
        public array $unmappedColumns,
        public array $issues,
    ) {}
}
