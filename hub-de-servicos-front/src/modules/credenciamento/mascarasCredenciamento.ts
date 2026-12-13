export type MascaraCredenciamento = 'cpf' | 'cnpj' | 'documento' | 'telefone' | 'cep' | 'moeda'

function aplicarSeparadores(valor: string, separadores: Record<number, string>) {
  return [...valor].reduce(
    (resultado, caractere, indice) => resultado + (separadores[indice] ?? '') + caractere,
    '',
  )
}

export function mascararDocumento(valor: string, formato: 'cpf' | 'cnpj' | 'documento') {
  const alfanumericos = formato === 'cnpj' || formato === 'documento'
  const caracteres = valor.toUpperCase().replace(alfanumericos ? /[^0-9A-Z]/g : /\D/g, '')
  const cnpj =
    formato === 'cnpj' ||
    (formato === 'documento' && (/[A-Z]/.test(caracteres) || caracteres.length > 11))
  return cnpj
    ? aplicarSeparadores(caracteres.slice(0, 14), { 2: '.', 5: '.', 8: '/', 12: '-' })
    : aplicarSeparadores(caracteres.slice(0, 11), { 3: '.', 6: '.', 9: '-' })
}

function digitosTelefone(valor: string) {
  let digitos = valor.replace(/\D/g, '')
  if (
    (valor.trim().startsWith('+55') || (digitos.length >= 12 && digitos.length <= 13)) &&
    digitos.startsWith('55')
  ) {
    digitos = digitos.slice(2)
  }
  return digitos.slice(0, 11)
}

export function mascararTelefone(valor: string) {
  const digitos = digitosTelefone(valor)
  if (digitos.length < 2) return digitos ? `(${digitos}` : ''
  const ddd = digitos.slice(0, 2)
  const restante = digitos.slice(2)
  if (!restante) return `(${ddd})`
  const corte = restante.startsWith('9') || restante.length === 9 ? 5 : 4
  const prefixo = restante.slice(0, corte)
  const sufixo = restante.slice(corte)
  return sufixo ? `(${ddd}) ${prefixo}-${sufixo}` : `(${ddd}) ${prefixo}`
}

export function mascararCep(valor: string) {
  return aplicarSeparadores(valor.replace(/\D/g, '').slice(0, 8), { 5: '-' })
}

function formatarCentavos(digitos: string) {
  if (!digitos) return ''
  const centavos = Number(digitos.slice(0, 12))
  return new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' }).format(
    centavos / 100,
  )
}

export function mascararEntrada(valor: string, mascara: MascaraCredenciamento) {
  switch (mascara) {
    case 'cpf':
    case 'cnpj':
    case 'documento':
      return mascararDocumento(valor, mascara)
    case 'telefone':
      return mascararTelefone(valor)
    case 'cep':
      return mascararCep(valor)
    case 'moeda':
      return formatarCentavos(valor.replace(/\D/g, '').slice(0, 12))
  }
}

export function documentoParaBackend(valor: string) {
  return valor.replace(/[^0-9A-Z]/gi, '').toUpperCase()
}

export function telefoneParaBackend(valor: string) {
  const nacional = digitosTelefone(valor)
  return nacional ? `+55${nacional}` : ''
}

export function dinheiroParaBackend(valor: string) {
  const digitos = valor.replace(/\D/g, '').slice(0, 12)
  if (!digitos) return null
  const centavos = digitos.padStart(3, '0')
  const inteiro = centavos.slice(0, -2).replace(/^0+(?=\d)/, '') || '0'
  return `${inteiro}.${centavos.slice(-2)}`
}
