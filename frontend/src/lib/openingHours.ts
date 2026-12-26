/**
 * Le o campo opening_hours do OpenStreetMap, so no formato comum
 * ("Mo-Th 18:00-01:00; Su off"). Qualquer outra coisa vira null: melhor
 * nao mostrar o lugar do que afirmar que esta aberto.
 */
const DAYS = ['Su', 'Mo', 'Tu', 'We', 'Th', 'Fr', 'Sa'];

type Week = [number, number][][];

function days(spec: string): number[] | null {
  const out: number[] = [];
  for (const part of spec.split(',')) {
    const [from, to = from] = part.trim().split('-');
    if (from === 'PH' || from === 'SH') continue;
    const a = DAYS.indexOf(from);
    const b = DAYS.indexOf(to);
    if (a < 0 || b < 0) return null;
    for (let day = a; ; day = (day + 1) % 7) {
      out.push(day);
      if (day === b) break;
    }
  }
  return out;
}

function parse(value: string): Week | null {
  const week: Week = [[], [], [], [], [], [], []];
  if (value.trim() === '24/7') return week.map(() => [[0, 1440]]);
  for (const rule of value.split(';').map((item) => item.trim()).filter(Boolean)) {
    const match = /^(?:((?:(?:Mo|Tu|We|Th|Fr|Sa|Su|PH|SH)[-, ]*)+?)\s*)?(off|closed|(?:\d{1,2}:\d{2}\s*-\s*\d{1,2}:\d{2}[,\s]*)+)$/.exec(rule);
    if (!match) return null;
    const on = match[1] ? days(match[1].replace(/\s+/g, '').replace(/,$/, '')) : [0, 1, 2, 3, 4, 5, 6];
    if (!on) return null;
    const spans: [number, number][] = [...match[2].matchAll(/(\d{1,2}):(\d{2})\s*-\s*(\d{1,2}):(\d{2})/g)].map((m) => {
      const start = Number(m[1]) * 60 + Number(m[2]);
      const end = Number(m[3]) * 60 + Number(m[4]);
      return [start, end <= start ? end + 1440 : end];
    });
    for (const day of on) week[day] = spans;
  }
  return week;
}

/** Minuto (contado do inicio do dia) em que fecha, se estiver aberto no instante; senao null. */
export function openUntil(value: string | null | undefined, when: Date): number | null {
  const week = value ? parse(value) : null;
  if (!week) return null;
  const day = when.getDay();
  const now = when.getHours() * 60 + when.getMinutes();
  for (const [start, end] of week[day]) if (now >= start && now < end) return end;
  for (const [, end] of week[(day + 6) % 7]) if (now + 1440 < end) return end - 1440;
  return null;
}

export function closingLabel(minute: number) {
  const hour = String(Math.floor(minute / 60) % 24).padStart(2, '0');
  const rest = minute % 60;
  return `até ${hour}h${rest ? String(rest).padStart(2, '0') : ''}`;
}
