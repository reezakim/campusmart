<?php

namespace App\Services\Catalog;

readonly class UniversityImportOptions
{
    public function __construct(
        public string $sourceSystem = 'pddikti',
        public string $sourceDataset = 'Data Perguruan Tinggi Tahun 2025',
        public ?string $sourceAcademicYear = '2024',
        public ?string $sourcePublishedAt = '2026-04-13',
        public ?string $sourceUrl = 'https://data.kemdiktisaintek.go.id/dataset/perguruan-tinggi',
        public bool $dryRun = false,
        public ?string $sheetName = null,
    ) {}
}
