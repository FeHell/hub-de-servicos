type CatalogoEnum = Readonly<Record<string, string>>

export const rotulosEnum = {
  statusUsuario: {
    ATIVO: 'Ativo',
    BLOQUEADO: 'Bloqueado',
    PENDENTE: 'Pendente',
    INATIVO: 'Inativo',
  },
  statusCadastro: {
    ATIVO: 'Ativo',
    INATIVO: 'Inativo',
  },
  statusPermissao: {
    ATIVO: 'Ativa',
    INATIVO: 'Inativa',
  },
  tipoAcesso: {
    PLATAFORMA: 'Administrador da plataforma',
    APLICACAO: 'Administrador de aplicação',
    USUARIO: 'Usuário',
  },
  modalidadeCredenciamento: {
    INDIVIDUAL: 'Pessoa Física',
    CORPORATION: 'Pessoa Jurídica',
  },
  tipoTelefoneCredenciamento: {
    CELULAR: 'Celular',
    FIXO: 'Fixo',
  },
  tipoContaBancaria: {
    CORRENTE: 'Conta corrente',
    POUPANCA: 'Conta poupança',
  },
  tipoTitularConta: {
    INDIVIDUAL: 'Pessoa Física',
    COMPANY: 'Pessoa Jurídica',
  },
  ambienteStone: {
    DEV: 'Desenvolvimento',
    PROD: 'Produção',
  },
  situacaoRecebedor: {
    NAO_ENVIADO: 'Não enviado',
    EM_ANALISE: 'Em análise',
    FALHA: 'Falha',
    INDETERMINADO: 'Resultado indeterminado',
    CRIADO: 'Criado na Stone',
    AGUARDANDO_NOVA_SUBMISSAO: 'Aguardando nova submissão',
  },
  statusPagarme: {
    REGISTRATION: 'Cadastro recebido',
    AFFILIATION: 'Afiliação em análise',
    ACTIVE: 'Ativo',
    REFUSED: 'Recusado',
    SUSPENDED: 'Suspenso',
    INACTIVE: 'Inativo',
    BLOCKED: 'Bloqueado',
  },
  modalidadeJornada: {
    DATA_ESPECIFICA: 'Data específica',
    INTERVALO_DATAS: 'Intervalo de datas',
  },
  tipoServicoContratado: {
    PUSH: 'Push',
    BANNER: 'Banner',
  },
  situacaoExecucaoServico: {
    PROCESSANDO: 'Processando',
    FALHA: 'Falha',
    EXPIRADO: 'Expirado',
    PENDENTE: 'Pendente',
    AGENDADO: 'Agendado',
    EXECUTADO: 'Executado',
    CANCELADO: 'Cancelado',
  },
  situacaoExecucaoAgregada: {
    PROCESSANDO: 'Processando',
    FALHA: 'Falha',
    EXPIRADO: 'Expirado',
    PENDENTE: 'Pendente',
    AGENDADO: 'Agendado',
    EXECUTADO: 'Executado',
    CANCELADO: 'Cancelado',
    MISTA: 'Mista',
  },
  situacaoPagamentoServico: {
    PENDENTE: 'Pendente',
    PAGO: 'Pago',
    ESTORNADO: 'Estornado',
  },
  formaPagamento: {
    CARTAO: 'Cartão',
    PIX: 'PIX',
  },
  statusPagamentoAnuncio: {
    PROCESSANDO: 'Processando',
    PENDENTE: 'Pendente',
    PAGO: 'Pago',
    RECUSADO: 'Recusado',
    EXPIRADO: 'Expirado',
    ESTORNADO: 'Estornado',
    ERRO: 'Erro',
    CANCELADO: 'Cancelado',
    INDETERMINADO: 'Indeterminado',
  },
  permissao: {
    PLATAFORMA_EMPRESA: 'Empresa',
    PLATAFORMA_TRABALHADOR: 'Trabalhador',
    PLATAFORMA_ADMINISTRAR: 'Administrador da plataforma',
    PLATAFORMA_ANALISTA: 'Analista da plataforma',
    PLATAFORMA_VISITANTE: 'Visitante da plataforma',
    APLICACAO_ADMINISTRAR: 'Administrador de aplicação',
  },
} as const satisfies Record<string, CatalogoEnum>

type GrupoEnum = keyof typeof rotulosEnum
export type ValorEnum<G extends GrupoEnum> = Extract<keyof (typeof rotulosEnum)[G], string>

const ausentes = new Set<string>()

export function traduzirEnum(grupo: GrupoEnum, valor: string, nomeCatalogado?: string | null) {
  const catalogo: CatalogoEnum = rotulosEnum[grupo]
  if (Object.hasOwn(catalogo, valor)) return catalogo[valor]!

  const nome = nomeCatalogado?.trim()
  if (nome && nome.toUpperCase() !== valor.toUpperCase()) return nome

  const chave = `${grupo}.${valor}`
  if (import.meta.env.DEV && !ausentes.has(chave)) {
    ausentes.add(chave)
    console.warn(`Tradução de enum ausente: ${chave}`)
  }
  return grupo === 'permissao' ? 'Permissão sem rótulo' : 'Não identificado'
}

export function opcoesEnum<G extends GrupoEnum>(grupo: G) {
  const valores = Object.keys(rotulosEnum[grupo]) as ValorEnum<G>[]
  return valores.map((valor) => ({ valor, texto: traduzirEnum(grupo, valor) }))
}
