const FUSO = 'America/Sao_Paulo'

const formatadorDataHora = new Intl.DateTimeFormat('pt-BR', {
  timeZone: FUSO,
  dateStyle: 'short',
  timeStyle: 'short',
})
const formatadorMoeda = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' })

export function formatarDataHora(valor: string | null | undefined) {
  if (!valor) return '—'
  const data = new Date(valor)
  return Number.isNaN(data.getTime()) ? valor : formatadorDataHora.format(data)
}

export function formatarDataIso(valor: string | null | undefined) {
  if (!valor) return '—'
  const partes = /^(\d{4})-(\d{2})-(\d{2})$/.exec(valor)
  return partes ? `${partes[3]}/${partes[2]}/${partes[1]}` : valor
}

export function duracaoBanner(inicio: string | null, fim: string | null) {
  if (!inicio || !fim) return ''
  const minutos = Math.round((Date.parse(fim) - Date.parse(inicio)) / 60_000)
  if (!Number.isFinite(minutos) || minutos <= 0) return 'Confira o período'
  const horas = Math.floor(minutos / 60)
  return minutos % 60
    ? `${horas} h ${minutos % 60} min`
    : `${horas} ${horas === 1 ? 'hora' : 'horas'}`
}

export function formatarHora(valor: string | null | undefined) {
  if (!valor) return '—'
  return valor.slice(0, 5)
}

export function formatarMoeda(centavos: number) {
  return formatadorMoeda.format(centavos / 100)
}

export function formatarCoordenada(valor: number | null | undefined) {
  if (valor === null || valor === undefined) return '—'
  return new Intl.NumberFormat('pt-BR', { maximumFractionDigits: 6 }).format(valor)
}

export function formatarTextoOuTraco(valor: string | number | null | undefined) {
  if (valor === null || valor === undefined || valor === '') return '—'
  return String(valor)
}
