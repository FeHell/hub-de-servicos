export type PublicoMarketing = 'TODOS' | 'EMPRESAS' | 'TRABALHADORES'
export type StatusDisparoPush =
  'PROCESSANDO' | 'ENVIADO' | 'PARCIAL' | 'FALHOU' | 'SEM_DESTINATARIOS'

export interface MensagemMarketing {
  id: string
  titulo: string
  conteudo: string
  publico: PublicoMarketing
  idAutor: string
  criadoEm: string
  atualizadoEm: string
  ultimoDisparoEm: string | null
  ultimoStatusDisparo: StatusDisparoPush | null
  totalUltimoDisparo: number
  aceitosUltimoDisparo: number
  falhasUltimoDisparo: number
}

export interface DisparoPush {
  id: string
  idMensagem: string
  titulo: string
  conteudo: string
  publico: PublicoMarketing
  status: StatusDisparoPush
  solicitadoEm: string
  concluidoEm: string | null
  totalDestinatarios: number
  totalAceitos: number
  totalFalhas: number
  erroResumo: string | null
}

export interface Pagina<T> {
  itens: T[]
  pagina: number
  tamanho: number
  total: number
}

export interface DadosMensagemMarketing {
  titulo: string
  conteudo: string
  publico: PublicoMarketing
}

export interface FiltrosMarketing {
  texto: string
  publico: PublicoMarketing | ''
}
