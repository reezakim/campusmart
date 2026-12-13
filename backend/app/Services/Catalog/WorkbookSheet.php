<?php

namespace App\Services\Catalog;

readonly class WorkbookSheet
{
    /**
     * @param  list<string>  $headers
     * @param  list<array{row_number: int, values: array<string, ?string>}>  $rows
     */
    public function __construct(
        public string $sheetName,
        public array $headers,
        public array $rows,
    ) {}
}
