# CampusMart — Official University Data Sources

Prepared: 13 December 2026

## 1. Recommended official sources

### A. Main institution directory workbook

**Portal page:** https://data.kemdiktisaintek.go.id/dataset/perguruan-tinggi

**Dataset title:** `Data Perguruan Tinggi Tahun 2025`

Verified portal metadata on 13 December 2026:
- Portal page date shown: 13 April 2026.
- File: `Perguruan Tinggi.xlsx` (XLSX, portal shows 558.10 KB).
- Access: public.
- Producer / data steward: Ditjen Dikti / Pusdatin.
- Source: Pangkalan Data Pendidikan Tinggi (PDDikti).
- Important caveat: the dataset description explicitly says it contains the list of higher-education institutions for academic year 2024. The title “Tahun 2025” must not be interpreted as proof that the rows describe academic year 2025 or are current as of December 2026.

The national data portal metadata lists terms including `Kode Instansi`, `Nama Instansi`, `ID DDP`, `Nama DDP`, `Sumber Referensi`, and `Tahun Tersedia`. This metadata is not a substitute for inspecting the actual spreadsheet header row. The importer must inspect and map real workbook columns.

### B. Complementary 2025 accreditation/institution list

**Portal page:** https://data.kemdiktisaintek.go.id/dataset/data-jumlah-perguruan-tinggi-dan-status-akreditasi-pada-tahun-2025

**Dataset title:** `Data Jumlah Perguruan Tinggi dan Status Akreditasi Pada Tahun 2025.`

Verified portal metadata on 13 December 2026:
- Published: 21 July 2026.
- File: `Perguruan Tinggi Terakreditasi.xlsx` (XLSX, portal shows 131.92 KB).
- Access: public.
- Producer: Pusdatin.
- Source: PDDikti.
- Description says the institution list is detailed by province, kabupaten/kota, NPSN, institution name, and institutional accreditation status.

This is a stronger source for the listed institution names, NPSN, regional labels, and accreditation status for the 2025 dataset. It should be treated as a dated snapshot, not a live API.

### C. National data catalog mirror

**Dataset page:** https://data.go.id/dataset/dataset/data-perguruan-tinggi-tahun-2025

Verified metadata on 13 December 2026:
- Dataset ID: `9314a0ff-58d5-404e-afc6-fbf9d6fe67f4`.
- Published: 4 September 2026.
- Modified: 4 November 2026.
- The XLSX resource was checked on 8 December 2026.
- Description still says academic year 2024.
- The portal marks the data as still in the process of fulfilling Satu Data Indonesia principles.

This page is useful for provenance and discovering the official file mirror. The canonical originating source remains the Kemdiktisaintek data portal.

## 2. What these sources do and do not provide

They are appropriate for creating a searchable institution directory.

Do not assume that they provide:
- Exact latitude/longitude for a physical campus entrance.
- A complete list of separate campuses/branches for every institution.
- Current operational status unless a status field is explicitly present and documented.
- A live API endpoint that CampusMart may call on every search.

The accreditation dataset explicitly describes institution name, NPSN, province, kabupaten/kota, and accreditation status. It does not claim to provide exact campus coordinates.

## 3. Import procedure for Antigravity

1. Open the official portal pages above.
2. Download the XLSX files manually or through the published download action. Do not scrape the PDDikti website or discover undocumented/private endpoints.
3. Put the main workbook temporarily at:
   `backend/database/seeders/data/perguruan-tinggi.xlsx`
4. Put the supplemental workbook temporarily at:
   `backend/database/seeders/data/perguruan-tinggi-akreditasi-2025.xlsx`
5. Inspect workbook sheet names, header rows, actual field names, duplicate rows, blank codes, and date/version information before writing the mapping.
6. Implement a dry-run import first. The dry run must report row count, invalid rows, duplicates, mapped columns, unmapped columns, and proposed insert/update counts.
7. Import the main directory to the universities master table. Merge accreditation/region fields from the supplement only where the source code match is exact and verified.
8. Never join rows by name alone when a stable source code exists. If a source code is absent or conflicts, preserve the row for manual review.
9. Record source dataset title, source URL, publication date/year, academic year described, and import timestamp.
10. Keep the raw XLSX out of Git unless its license and repository data policy are explicitly reviewed. Do not store the user's downloaded workbook in the app binary.

## 4. Campus location data strategy

The institution dataset is not a campus coordinate dataset.

For the `university_campuses` table:
- Seed only campuses whose physical addresses and points can be verified from an official university source or reliable geographic source.
- Keep coordinates nullable when unverified.
- Store the coordinate source and verification date.
- Do not use a province or regency centroid as a campus point.
- Do not assume every university has multiple campuses.
- Allow the user to place a pin for an unlisted or unverified campus.

Start with a small, verified curated set for institutions actually needed by early users. Expand deliberately; avoid creating thousands of invented campus records.

## 5. Future refresh policy

- Treat each published XLSX as a dated snapshot.
- Add a repeatable import command; do not run a full refresh on every app search.
- Before importing a newer workbook, dry-run and compare source codes and names.
- New rows may be inserted; changed display names/regions may be updated with provenance; missing rows must not be deleted automatically.
- If a source row disappears, mark it for review rather than hard-deleting a university record that may already be linked to user profiles.
- Preserve a source version/import log so an accidental source change can be traced.

## 6. Source links

- Kemdiktisaintek — Data Perguruan Tinggi Tahun 2025: https://data.kemdiktisaintek.go.id/dataset/perguruan-tinggi
- Kemdiktisaintek — 2025 institution/accreditation list: https://data.kemdiktisaintek.go.id/dataset/data-jumlah-perguruan-tinggi-dan-status-akreditasi-pada-tahun-2025
- Satu Data Indonesia — Data Perguruan Tinggi Tahun 2025: https://data.go.id/dataset/dataset/data-perguruan-tinggi-tahun-2025
- PDDikti: https://pddikti.kemdiktisaintek.go.id/

## 7. Verification notes

The XLSX files were not bundled with this planning pack. The current web-readable portal metadata was checked, but the actual workbook contents were not inspected as part of this pack creation. Antigravity must inspect the downloaded workbook before finalizing field mapping or claiming the database is populated.
