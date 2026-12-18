import { useAutenticacao } from '@/modules/autenticacao/stores/autenticacao'
import type { ValorEnum } from '@/shared/traducoes/enums'

export interface ConfiguracaoExterna {
  chave: string
  configurada: boolean
  sensivel: boolean
  status: ValorEnum<'statusCadastro'>
  valor?: string
}

export interface ServicoExterno {
  servico: string
  configuracoes: ConfiguracaoExterna[]
}

export interface CreditosHcti {
  inicio: string | null
  fim: string | null
  consumidos: number | null
  cota: number | null
  disponiveis: number | null
}

export interface ParametrosAnuncio {
  precoPushPorData: number
  precoBannerPorPeriodo: number
  horasPorPeriodoBanner: number
  maximoPeriodosBanner: number
}

export type AmbienteContaRecebimento = 'DEV' | 'PROD'
export type SituacaoContaRecebimento =
  'NAO_CADASTRADO' | 'EM_ANALISE' | 'FALHA' | 'INDETERMINADO' | 'CRIADO' | 'EXCLUIDO'

export interface ContaRecebimentoPlataforma {
  ambiente: AmbienteContaRecebimento
  situacao: SituacaoContaRecebimento
  statusProvedor: string | null
  erro: string | null
  camposRecusados: string[]
  idRecebedor: string | null
  atualizadoEm: string | null
  aprovada: boolean
  dados: import('@/modules/credenciamento/contratos').DadosCredenciamento | null
}

export interface MunicipioCredenciamento {
  codigoIbge: number
  nome: string
  uf: string
}

const base = '/admin/configuracoes'
const servicos = `${base}/servicos`
const detalheServico = (servico: string) => `${servicos}/${encodeURIComponent(servico)}`
const parametrosAnuncio = `${base}/anuncios`
const contasRecebimento = `${base}/stone/contas-recebimento`

export function useConfiguracaoApi() {
  const { requisitarAutenticado: requisitar } = useAutenticacao()
  return {
    consultarDevMode: () => requisitar<{ devMode: boolean }>(`${base}/dev-mode`),
    alterarDevMode: (devMode: boolean) =>
      requisitar<{ devMode: boolean }>(`${base}/dev-mode`, { metodo: 'PUT', corpo: { devMode } }),
    consultarMonitorServicos: () => requisitar<{ ativo: boolean }>(`${base}/monitor-servicos`),
    alterarMonitorServicos: (ativo: boolean) =>
      requisitar<{ ativo: boolean }>(`${base}/monitor-servicos`, {
        metodo: 'PUT',
        corpo: { ativo },
      }),
    consultarParametrosAnuncio: () => requisitar<ParametrosAnuncio>(parametrosAnuncio),
    atualizarParametrosAnuncio: (dados: ParametrosAnuncio) =>
      requisitar<ParametrosAnuncio>(parametrosAnuncio, { metodo: 'PUT', corpo: dados }),
    listarServicos: () => requisitar<ServicoExterno[]>(servicos),
    consultarCreditosHcti: (ambiente: 'DEV' | 'PROD') =>
      requisitar<CreditosHcti>(`${detalheServico('HTML_CSS_TO_IMAGE')}/${ambiente}/creditos`),
    consultarServico: (servico: string) => requisitar<ServicoExterno>(detalheServico(servico)),
    atualizarServico: (servico: string, valores: Record<string, string>) =>
      requisitar<ServicoExterno>(detalheServico(servico), {
        metodo: 'PUT',
        corpo: { valores },
      }),
    consultarContaRecebimento: (ambiente: AmbienteContaRecebimento) =>
      requisitar<ContaRecebimentoPlataforma>(`${contasRecebimento}/${ambiente}`),
    consultarMunicipios: (nome: string) =>
      requisitar<MunicipioCredenciamento[]>(
        `${contasRecebimento}/municipios?nome=${encodeURIComponent(nome)}`,
      ),
    salvarContaRecebimento: (
      ambiente: AmbienteContaRecebimento,
      dados: import('@/modules/credenciamento/contratos').DadosCredenciamento,
    ) =>
      requisitar<ContaRecebimentoPlataforma>(`${contasRecebimento}/${ambiente}`, {
        metodo: 'PUT',
        corpo: { dados },
      }),
    consultarAndamentoContaRecebimento: (ambiente: AmbienteContaRecebimento) =>
      requisitar<ContaRecebimentoPlataforma>(`${contasRecebimento}/${ambiente}/consulta`, {
        metodo: 'POST',
      }),
    excluirContaRecebimento: (ambiente: AmbienteContaRecebimento) =>
      requisitar<ContaRecebimentoPlataforma>(`${contasRecebimento}/${ambiente}`, {
        metodo: 'DELETE',
      }),
  }
}
