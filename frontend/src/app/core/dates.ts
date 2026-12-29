/** Las fechas viajan como AAAA-MM-DD, sin hora ni zona. */
const DAY = new Intl.DateTimeFormat('es-AR', {
  day: 'numeric',
  month: 'short',
  year: 'numeric',
  timeZone: 'UTC',
});

export function formatDay(date: string): string {
  return DAY.format(new Date(date));
}

export function today(): string {
  const now = new Date();
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`;
}

export function nightsBetween(checkIn: string, checkOut: string): number {
  return Math.round((Date.parse(checkOut) - Date.parse(checkIn)) / 86_400_000);
}

/** null cuando el par de fechas sirve (o no hay ninguna). */
export function datesProblem(checkIn: string, checkOut: string): string | null {
  if (!checkIn && !checkOut) {
    return null;
  }
  if (!checkIn || !checkOut) {
    return 'Elegí las dos fechas';
  }
  if (checkIn < today()) {
    return 'La llegada no puede ser en el pasado';
  }
  return checkOut > checkIn ? null : 'La salida tiene que ser después de la llegada';
}
