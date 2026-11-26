import type { ValorEnum } from '@/shared/traducoes/enums'

export type ModalidadeCredenciamento = ValorEnum<'modalidadeCredenciamento'>
export type AmbienteStone = ValorEnum<'ambienteStone'>
export type SituacaoRecebedor = ValorEnum<'situacaoRecebedor'>
export type StatusPagarme = ValorEnum<'statusPagarme'>
export type TipoTelefoneCredenciamento = ValorEnum<'tipoTelefoneCredenciamento'>
export type TipoContaBancaria = ValorEnum<'tipoContaBancaria'>
export type TipoTitularConta = ValorEnum<'tipoTitularConta'>
export type ConfirmacaoAlteracao = 'SUBMISSAO' | 'APROVACAO'

export interface EnderecoCredenciamento {
  cep?: string | null
  logradouro?: string | null
  numero?: string | null
  complemento?: string | null
  bairro?: string | null
  cidade?: string | null
  uf?: string | null
  pontoReferencia?: string | null
}

export interface PessoaFisicaCredenciamento {
  nome?: string | null
  cpf?: string | null
  email?: string | null
  telefone?: string | null
  tipoTelefone?: TipoTelefoneCredenciamento | null
  siteUrl?: string | null
  nascimento?: string | null
  profissao?: string | null
  rendaMensal?: string | number | null
  endereco?: EnderecoCredenciamento | null
}

export interface EmpresaCredenciamento {
  razaoSocial?: string | null
  nomeFantasia?: string | null
  cnpj?: string | null
  email?: string | null
  telefone?: string | null
  tipoTelefone?: TipoTelefoneCredenciamento | null
  faturamento?: string | number | null
  faturamentoAnual?: string | number | null
  siteUrl?: string | null
  tipoSocietario?: string | null
  dataFundacao?: string | null
  endereco?: EnderecoCredenciamento | null
}

export interface RepresentanteCredenciamento {
  nome?: string | null
  cpf?: string | null
  email?: string | null
  telefone?: string | null
  tipoTelefone?: TipoTelefoneCredenciamento | null
  nascimento?: string | null
  profissao?: string | null
  renda?: string | number | null
  rendaMensal?: string | number | null
  representanteLegal?: boolean | null
  socioQsa?: boolean | null
  endereco?: EnderecoCredenciamento | null
}

export interface ContaBancariaCredenciamento {
  titular?: string | null
  documento?: string | null
  tipoTitular?: TipoTitularConta | null
  tipo?: TipoContaBancaria | null
  banco?: string | null
  agencia?: string | null
  digitoAgencia?: string | null
  conta?: string | null
  digitoConta?: string | null
}

export interface DadosCredenciamento {
  modalidade?: ModalidadeCredenciamento | null
  pessoaFisica?: PessoaFisicaCredenciamento | null
  empresa?: EmpresaCredenciamento | null
  representante?: RepresentanteCredenciamento | null
  contaBancaria?: ContaBancariaCredenciamento | null
}

export interface PendenciaCredenciamento {
  campo: string
  mensagem: string
}

export interface CompletudeCredenciamento {
  apto: boolean
  faltantes: PendenciaCredenciamento[]
  invalidos: PendenciaCredenciamento[]
  confirmacoes: PendenciaCredenciamento[]
}

export interface RecebedorCredenciamento {
  ambiente: AmbienteStone
  situacao: SituacaoRecebedor
  statusProvedor: StatusPagarme | null
  erro: string | null
  pendencias: PendenciaCredenciamento[]
  versao: number | null
  podeEnviar: boolean
  podeConsultar: boolean
  orientacao: string | null
  podeReenviar: boolean
  emProcessamento: boolean
  envioAceito: boolean
  tentativa: string | null
}

export interface Credenciamento {
  id: string
  provedor: 'STONE'
  dados: DadosCredenciamento
  atualizadoEm: string
  completude: CompletudeCredenciamento
  versao: number
  recebedor: RecebedorCredenciamento
}

export interface CredenciamentoResumo {
  id: string
  provedor: 'STONE'
  nomeCliente: string | null
  telefone: string | null
  modalidade: ModalidadeCredenciamento | null
  atualizadoEm: string
  versao: number
  completude: CompletudeCredenciamento
  recebedor: RecebedorCredenciamento
}

export interface Pagina<T> {
  itens: T[]
  pagina: number
  tamanho: number
  total: number
}

export interface FiltrosCredenciamento {
  nome: string
  telefone: string
}
