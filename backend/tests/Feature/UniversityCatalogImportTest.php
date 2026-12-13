<?php

namespace Tests\Feature;

use App\Models\University;
use App\Models\UniversityCampus;
use App\Services\Catalog\UniversityCatalogImporter;
use App\Services\Catalog\UniversityImportOptions;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Tests\TestCase;
use ZipArchive;

class UniversityCatalogImportTest extends TestCase
{
    use RefreshDatabase;

    /** @var list<string> */
    private array $tempFiles = [];

    protected function tearDown(): void
    {
        foreach ($this->tempFiles as $file) {
            if (is_file($file)) {
                @unlink($file);
            }
        }
        $this->tempFiles = [];

        parent::tearDown();
    }

    public function test_valid_xlsx_import_preserves_leading_zeroes_provenance_and_no_fake_campuses(): void
    {
        $path = $this->createXlsx([
            ['npsn', 'kelompok', 'kelompok_1', 'lembaga', 'nama_pt', 'nm_bp', 'provinsi_pt', 'Kabupaten_pt', 'website'],
            ['001058  ', 'Negeri', 'PTN', 'Kemdiktisaintek', 'TEST ONLY Universitas Contoh Barat', 'Universitas', 'Prov. Aceh', 'Kab. Aceh Barat', 'contoh-barat.ac.id'],
            ['035008 ', 'Swasta', 'PTS', 'LLDIKTI III', 'TEST ONLY Politeknik Contoh Pusat', 'Politeknik', 'Prov. D.K.I. Jakarta', 'Kota Jakarta Pusat', 'contoh-pusat.ac.id'],
        ]);

        $this->artisan('catalog:import-universities', [
            'file' => $path,
            '--dataset' => 'TEST ONLY Directory 2025',
            '--academic-year' => '2024',
            '--published-at' => '2026-04-13',
            '--source-url' => 'https://data.kemdiktisaintek.go.id/dataset/perguruan-tinggi',
        ])->assertSuccessful();

        $this->assertDatabaseCount('universities', 2);
        $this->assertDatabaseCount('university_campuses', 0);

        $first = University::where('source_code', '001058')->firstOrFail();
        $this->assertSame('001058', $first->source_code);
        $this->assertSame('001058', $first->npsn);
        $this->assertSame('TEST ONLY Universitas Contoh Barat', $first->name);
        $this->assertSame('test only universitas contoh barat', $first->normalized_name);
        $this->assertSame('Universitas', $first->institution_type);
        $this->assertSame('Negeri', $first->institution_group);
        $this->assertSame('PTN', $first->institution_group_code);
        $this->assertSame('Prov. Aceh', $first->province);
        $this->assertSame('Kab. Aceh Barat', $first->regency);
        $this->assertNull($first->accreditation_status);
        $this->assertSame('TEST ONLY Directory 2025', $first->source_dataset);
        $this->assertSame('2024', $first->source_academic_year);
        $this->assertSame('2026-04-13', $first->source_published_at?->format('Y-m-d'));
        $this->assertNotNull($first->last_imported_at);
        $this->assertSame('contoh-barat.ac.id', $first->source_metadata['extra_columns']['website'] ?? null);
        $this->assertSame('Kemdiktisaintek', $first->source_metadata['extra_columns']['lembaga'] ?? null);
    }

    public function test_dry_run_does_not_modify_database(): void
    {
        $path = $this->createXlsx([
            ['npsn', 'nama_pt', 'provinsi_pt'],
            ['001001', 'TEST ONLY Universitas Satu', 'Prov. Jawa Barat'],
        ]);

        $this->artisan('catalog:import-universities', [
            'file' => $path,
            '--dry-run' => true,
        ])
            ->expectsOutputToContain('[DRY-RUN]')
            ->assertSuccessful();

        $this->assertDatabaseCount('universities', 0);
    }

    public function test_reimporting_same_file_is_idempotent_without_duplicates(): void
    {
        $path = $this->createXlsx([
            ['npsn', 'nama_pt', 'provinsi_pt', 'Kabupaten_pt'],
            ['001058', 'TEST ONLY Universitas Contoh', 'Prov. Aceh', 'Kab. Aceh Barat'],
            ['035008', 'TEST ONLY Politeknik Contoh', 'Prov. D.K.I. Jakarta', 'Kota Jakarta Pusat'],
        ]);

        $importer = app(UniversityCatalogImporter::class);
        $options = new UniversityImportOptions(sourceDataset: 'TEST ONLY Snapshot');

        $firstRun = $importer->importDirectory($path, $options);
        $this->assertSame(2, $firstRun->inserted);
        $this->assertSame(0, $firstRun->updated);
        $this->assertSame(0, $firstRun->unchanged);

        $secondRun = $importer->importDirectory($path, $options);
        $this->assertSame(0, $secondRun->inserted);
        $this->assertSame(0, $secondRun->updated);
        $this->assertSame(2, $secondRun->unchanged);
        $this->assertDatabaseCount('universities', 2);
    }

    public function test_updating_record_updates_in_place_and_does_not_delete_missing_rows(): void
    {
        $v1 = $this->createXlsx([
            ['npsn', 'nama_pt', 'provinsi_pt'],
            ['001001', 'TEST ONLY Kampus Lama', 'Prov. Jawa Barat'],
            ['001002', 'TEST ONLY Kampus Tetap Ada', 'Prov. Jawa Tengah'],
        ]);

        $v2 = $this->createXlsx([
            ['npsn', 'nama_pt', 'provinsi_pt'],
            ['001001', 'TEST ONLY Kampus Diperbarui', 'Prov. Jawa Barat'],
        ]);

        $importer = app(UniversityCatalogImporter::class);
        $importer->importDirectory($v1, new UniversityImportOptions(sourceDataset: 'TEST ONLY v1'));

        $result = $importer->importDirectory($v2, new UniversityImportOptions(sourceDataset: 'TEST ONLY v2'));

        $this->assertSame(0, $result->inserted);
        $this->assertSame(1, $result->updated);
        $this->assertDatabaseCount('universities', 2);

        $updated = University::where('source_code', '001001')->firstOrFail();
        $this->assertSame('TEST ONLY Kampus Diperbarui', $updated->name);
        $this->assertSame('test only kampus diperbarui', $updated->normalized_name);
        $this->assertSame('TEST ONLY v2', $updated->source_dataset);

        // Missing row from v2 MUST remain in database (never hard-deleted).
        $this->assertDatabaseHas('universities', [
            'source_code' => '001002',
            'name' => 'TEST ONLY Kampus Tetap Ada',
        ]);
    }

    public function test_duplicates_conflicts_and_missing_codes_are_reported_and_skipped(): void
    {
        $path = $this->createXlsx([
            ['npsn', 'nama_pt', 'provinsi_pt'],
            ['001001', 'TEST ONLY Universitas Asli', 'Prov. Bali'],
            ['001001', 'TEST ONLY Universitas Asli', 'Prov. Bali'],
            ['001001', 'TEST ONLY Nama Konflik', 'Prov. Bali'],
            ['', 'TEST ONLY Tanpa Kode', 'Prov. Bali'],
            ['001003', '', 'Prov. Bali'],
        ]);

        $importer = app(UniversityCatalogImporter::class);
        $result = $importer->importDirectory($path, new UniversityImportOptions(sourceDataset: 'TEST ONLY Issues'));

        $this->assertSame(1, $result->inserted);
        $this->assertSame(4, $result->skipped);
        $this->assertSame(2, $result->duplicateCount);
        $this->assertSame(1, $result->conflictCount);
        $this->assertSame(1, $result->missingCodeCount);
        $this->assertSame(2, $result->invalidCount);
        $this->assertCount(4, $result->issues);
        $this->assertDatabaseCount('universities', 1);
        $this->assertDatabaseHas('universities', [
            'source_code' => '001001',
            'name' => 'TEST ONLY Universitas Asli',
        ]);
    }

    public function test_unknown_columns_are_reported_and_preserved_in_source_metadata(): void
    {
        $path = $this->createXlsx([
            ['npsn', 'nama_pt', 'kolom_baru_resmi', 'catatan_khusus'],
            ['009999', 'TEST ONLY Institut Baru', 'VAL-42', 'Ada catatan'],
        ]);

        $importer = app(UniversityCatalogImporter::class);
        $result = $importer->importDirectory($path, new UniversityImportOptions(sourceDataset: 'TEST ONLY Unknown Cols'));

        $this->assertSame(['kolom_baru_resmi', 'catatan_khusus'], $result->unmappedColumns);

        $uni = University::where('source_code', '009999')->firstOrFail();
        $this->assertSame('VAL-42', $uni->source_metadata['extra_columns']['kolom_baru_resmi'] ?? null);
        $this->assertSame('Ada catatan', $uni->source_metadata['extra_columns']['catatan_khusus'] ?? null);
    }

    public function test_accreditation_supplement_merges_by_exact_code_and_reports_unmatched(): void
    {
        $directory = $this->createXlsx([
            ['npsn', 'nama_pt', 'provinsi_pt', 'Kabupaten_pt'],
            ['001058', 'TEST ONLY Universitas A', 'Prov. Aceh', 'Kab. Aceh Barat'],
            ['001059', 'TEST ONLY Universitas B', 'Prov. Aceh', 'Kota Banda Aceh'],
        ]);

        $accreditation = $this->createXlsx([
            ['provinsi_pt', 'kab_kota_pt', 'npsn', 'nama_pt', 'akred_pt'],
            ['Prov. Aceh', 'Kab. Aceh Barat', '001058 ', 'TEST ONLY Universitas A', 'Baik Sekali'],
            ['Prov. Aceh', 'Kota Banda Aceh', '999999', 'TEST ONLY Universitas B', 'Unggul'],
        ]);

        $this->artisan('catalog:import-universities', [
            'file' => $directory,
            '--accreditation' => $accreditation,
            '--dataset' => 'TEST ONLY Main',
            '--accreditation-dataset' => 'TEST ONLY Akred 2025',
        ])->assertSuccessful();

        $uniA = University::where('source_code', '001058')->firstOrFail();
        $this->assertSame('Baik Sekali', $uniA->accreditation_status);
        $this->assertSame('TEST ONLY Akred 2025', $uniA->source_metadata['accreditation_source']['dataset'] ?? null);

        // Even though nama_pt matched, source_code 999999 does NOT match 001059 -> must NOT join by name!
        $uniB = University::where('source_code', '001059')->firstOrFail();
        $this->assertNull($uniB->accreditation_status);
        $this->assertDatabaseCount('universities', 2);

        // Re-running directory without accreditation column preserves merged accreditation_status.
        $this->artisan('catalog:import-universities', [
            'file' => $directory,
            '--dataset' => 'TEST ONLY Main',
        ])->assertSuccessful();
        $this->assertSame('Baik Sekali', $uniA->fresh()->accreditation_status);
    }

    public function test_invalid_workbook_and_missing_file_fail_cleanly(): void
    {
        $this->artisan('catalog:import-universities', [
            'file' => '/tmp/does-not-exist-campusmart.xlsx',
        ])->assertFailed();

        $corrupt = $this->tempFile('xlsx');
        file_put_contents($corrupt, 'not a real zip archive');

        $this->artisan('catalog:import-universities', [
            'file' => $corrupt,
        ])->assertFailed();

        $missingHeaders = $this->createXlsx([
            ['foo', 'bar'],
            ['1', '2'],
        ]);

        $this->artisan('catalog:import-universities', [
            'file' => $missingHeaders,
        ])->assertFailed();

        $this->assertDatabaseCount('universities', 0);
    }

    public function test_csv_import_preserves_string_codes_with_bom(): void
    {
        $csv = $this->tempFile('csv');
        $content = "\xEF\xBB\xBFnpsn,nama_pt,provinsi_pt,akred_pt\n\"001234\",\"TEST ONLY Universitas CSV\",\"Prov. Jawa Timur\",\"Unggul\"\n";
        file_put_contents($csv, $content);

        $this->artisan('catalog:import-universities', [
            'file' => $csv,
            '--dataset' => 'TEST ONLY CSV',
        ])->assertSuccessful();

        $this->assertDatabaseHas('universities', [
            'source_code' => '001234',
            'npsn' => '001234',
            'name' => 'TEST ONLY Universitas CSV',
            'accreditation_status' => 'Unggul',
        ]);
    }

    public function test_university_campuses_relation_supports_nullable_coordinates_and_cascade_delete(): void
    {
        $university = University::factory()->create([
            'source_code' => '001010',
            'npsn' => '001010',
            'name' => 'TEST ONLY Universitas Relasi',
        ]);

        $campus = UniversityCampus::factory()->create([
            'university_id' => $university->id,
            'name' => 'TEST ONLY Kampus Utama',
            'lat' => null,
            'lng' => null,
            'coordinate_source' => null,
            'is_primary' => true,
        ]);

        $this->assertCount(1, $university->campuses);
        $this->assertSame($university->id, $campus->university->id);
        $this->assertNull($campus->lat);
        $this->assertNull($campus->lng);

        $university->delete();
        $this->assertDatabaseCount('university_campuses', 0);
    }

    /** @param list<list<string>> $rows */
    private function createXlsx(array $rows): string
    {
        $path = $this->tempFile('xlsx');
        $zip = new ZipArchive;
        $opened = $zip->open($path, ZipArchive::CREATE | ZipArchive::OVERWRITE);
        $this->assertTrue($opened === true, 'Failed to create test XLSX zip');

        $zip->addFromString('[Content_Types].xml', <<<'XML'
<?xml version="1.0" encoding="UTF-8"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>
XML);

        $zip->addFromString('_rels/.rels', <<<'XML'
<?xml version="1.0" encoding="UTF-8"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>
XML);

        $zip->addFromString('xl/workbook.xml', <<<'XML'
<?xml version="1.0" encoding="UTF-8"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Sheet1" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>
XML);

        $zip->addFromString('xl/_rels/workbook.xml.rels', <<<'XML'
<?xml version="1.0" encoding="UTF-8"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>
XML);

        $sheetRows = '';
        foreach ($rows as $rowIdx => $cols) {
            $rNum = $rowIdx + 1;
            $sheetRows .= "<row r=\"{$rNum}\">";
            foreach ($cols as $colIdx => $val) {
                $colLetter = chr(ord('A') + $colIdx);
                $escaped = htmlspecialchars($val, ENT_XML1 | ENT_QUOTES, 'UTF-8');
                $sheetRows .= "<c r=\"{$colLetter}{$rNum}\" t=\"inlineStr\"><is><t>{$escaped}</t></is></c>";
            }
            $sheetRows .= '</row>';
        }

        $zip->addFromString('xl/worksheets/sheet1.xml', <<<XML
<?xml version="1.0" encoding="UTF-8"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <sheetData>{$sheetRows}</sheetData>
</worksheet>
XML);

        $zip->close();

        return $path;
    }

    private function tempFile(string $ext): string
    {
        $path = sys_get_temp_dir().'/campusmart_test_'.uniqid('', true).'.'.$ext;
        $this->tempFiles[] = $path;

        return $path;
    }
}
