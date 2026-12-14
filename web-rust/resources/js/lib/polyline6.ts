export interface GeoPoint {
  lat: number;
  lng: number;
}

/**
 * Decodes Valhalla precision-6 encoded polyline into [lat, lng] coordinates.
 */
export function decodePolyline6(encoded: string): GeoPoint[] {
  const points: GeoPoint[] = [];
  let index = 0;
  let lat = 0;
  let lng = 0;

  while (index < encoded.length) {
    let shift = 0;
    let result = 0;
    let byte: number;
    do {
      byte = encoded.charCodeAt(index++) - 63;
      result |= (byte & 0x1f) << shift;
      shift += 5;
    } while (byte >= 0x20 && index < encoded.length);
    const dlat = (result & 1) !== 0 ? ~(result >> 1) : result >> 1;
    lat += dlat;

    shift = 0;
    result = 0;
    do {
      byte = encoded.charCodeAt(index++) - 63;
      result |= (byte & 0x1f) << shift;
      shift += 5;
    } while (byte >= 0x20 && index < encoded.length);
    const dlng = (result & 1) !== 0 ? ~(result >> 1) : result >> 1;
    lng += dlng;

    points.push({ lat: lat / 1e6, lng: lng / 1e6 });
  }
  return points;
}

export function haversineMeters(a: GeoPoint, b: GeoPoint): number {
  const R = 6371000;
  const dLat = ((b.lat - a.lat) * Math.PI) / 180;
  const dLng = ((b.lng - a.lng) * Math.PI) / 180;
  const lat1 = (a.lat * Math.PI) / 180;
  const lat2 = (b.lat * Math.PI) / 180;
  const sinLat = Math.sin(dLat / 2);
  const sinLng = Math.sin(dLng / 2);
  const h = sinLat * sinLat + Math.cos(lat1) * Math.cos(lat2) * sinLng * sinLng;
  return 2 * R * Math.atan2(Math.sqrt(h), Math.sqrt(1 - h));
}

export function projectOntoPolyline(point: GeoPoint, polyline: GeoPoint[]): {
  nearestIndex: number;
  distanceMeters: number;
  remainingMeters: number;
} {
  if (polyline.length === 0) {
    return { nearestIndex: 0, distanceMeters: Number.POSITIVE_INFINITY, remainingMeters: 0 };
  }
  let bestIdx = 0;
  let bestDist = Number.POSITIVE_INFINITY;
  for (let i = 0; i < polyline.length; i++) {
    const d = haversineMeters(point, polyline[i]);
    if (d < bestDist) {
      bestDist = d;
      bestIdx = i;
    }
  }
  let remaining = 0;
  for (let i = bestIdx; i < polyline.length - 1; i++) {
    remaining += haversineMeters(polyline[i], polyline[i + 1]);
  }
  return { nearestIndex: bestIdx, distanceMeters: bestDist, remainingMeters: remaining };
}
