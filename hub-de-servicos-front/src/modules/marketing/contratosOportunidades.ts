export type ModalidadeJornada = 'DATA_ESPECIFICA' | 'INTERVALO_DATAS'
export type TipoServicoContratado = 'PUSH' | 'BANNER'
export type SituacaoExecucaoServico =
  'PENDENTE' | 'AGENDADO' | 'PROCESSANDO' | 'EXECUTADO' | 'CANCELADO' | 'FALHA' | 'EXPIRADO'
export type SituacaoExecucaoAgregada = SituacaoExecucaoServico | 'MISTA'
export type SituacaoPagamentoServico = 'PENDENTE' | 'PAGO' | 'ESTORNADO'
export type FormaPagamento = 'CARTAO' | 'PIX'

export interface PaginaOportunidades<T> {
  itens: T[]
  pagina: number
  tamanho: number
  total: number
}

export interface EmpresaResumoOportunidade {
  id: string
  nome: string | null
  login: string
  email: string
}

export interface OportunidadeListagem {
  id: string
  criadoEm: string
  empresa: EmpresaResumoOportunidade
  vagas: string[]
  quantidadeJornadas: number
  modalidadesJornada: ModalidadeJornada[]
  quantidadePush: number
  quantidadeBanner: number
  valorTotalCentavos: number
  situacaoExecucao: SituacaoExecucaoAgregada
}

export interface EmpresaDetalheOportunidade extends EmpresaResumoOportunidade {
  telefone: string | null
}

export interface AplicacaoOportunidade {
  id: string
  slug: string
  nome: string
}

export interface VagaOportunidade {
  rotulo: string
  personalizada: boolean
}

export interface LocalizacaoOportunidade {
  latitude: number | null
  longitude: number | null
  rotulo: string | null
}

export interface JornadaOportunidade {
  id: string
  modalidade: ModalidadeJornada
  dataInicio: string
  dataFim: string | null
  horaInicio: string
  horaFim: string | null
  criadoEm: string
}

export interface ServicoOportunidade {
  id: string
  tipoServico: TipoServicoContratado
  sequencia: number
  inicioEm: string | null
  fimEm: string | null
  valorCentavos: number
  situacaoPagamento: SituacaoPagamentoServico
  situacaoExecucao: SituacaoExecucaoServico
  motivoExecucao?: string | null
  criadoEm: string
  atualizadoEm: string
}

export interface CartaoPagamentoOportunidade {
  idCustomerPagarme: string | null
  idCartaoPagarme: string | null
  bandeira: string | null
  ultimosQuatro: string | null
  idPedidoPagarme: string | null
  statusPedidoPagarme: string | null
}

export interface PixPagamentoOportunidade {
  idPedidoPagarme: string | null
  idCobrancaPagarme: string | null
  idTransacaoPagarme: string | null
  endToEndId: string | null
  statusPedidoPagarme: string | null
  statusCobrancaPagarme: string | null
  expiraEm: string | null
  qrCode: string | null
  qrCodeUrl: string | null
  ultimoEventoId: string | null
}

export interface PagamentoOportunidade {
  forma: FormaPagamento
  id: string
  ambiente: string
  status: string
  valorCentavos: number
  precoPushCentavos: number
  precoBannerCentavos: number
  idRecebedorPlataforma: string | null
  mensagem: string | null
  criadoEm: string
  atualizadoEm: string
  cartao?: CartaoPagamentoOportunidade | null
  pix?: PixPagamentoOportunidade | null
}

export interface OportunidadeDetalhe {
  id: string
  criadoEm: string
  atualizadoEm: string
  empresa: EmpresaDetalheOportunidade
  aplicacao: AplicacaoOportunidade
  vagas: VagaOportunidade[]
  localizacao: LocalizacaoOportunidade | null
  jornadas: JornadaOportunidade[]
  servicos: ServicoOportunidade[]
  pagamento: PagamentoOportunidade
}

export interface FiltrosOportunidades {
  empresa: string
  vaga: string
  tipoServico: TipoServicoContratado | ''
  situacaoExecucao: SituacaoExecucaoServico | ''
  modalidade: ModalidadeJornada | ''
  criadoDe: string
  criadoAte: string
}
