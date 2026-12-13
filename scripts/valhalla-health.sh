#!/usr/bin/env bash
set -euo pipefail

BASE_URL="${VALHALLA_BASE_URL:-http://127.0.0.1:8002}"

echo "Checking Valhalla status at ${BASE_URL}/status ..."
curl -fsS "${BASE_URL}/status" | head -c 500
echo ""

echo "Running sample Bandung motor_scooter route check (Dago -> Cibiru) ..."
curl -fsS -X POST "${BASE_URL}/route" \
  -H "Content-Type: application/json" \
  -d '{
    "locations": [
      {"lat": -6.8915, "lon": 107.6107},
      {"lat": -6.9311, "lon": 107.7175}
    ],
    "costing": "motor_scooter",
    "directions_options": {"units": "kilometers", "language": "id-ID"}
  }' | head -c 500
echo ""
echo "Valhalla health check complete."
