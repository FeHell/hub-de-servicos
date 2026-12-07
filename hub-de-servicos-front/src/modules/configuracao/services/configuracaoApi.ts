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

const base = '/admin/configuracoes'
const servicos = `${base}/servicos`
const detalheServico = (servico: string) => `${servicos}/${encodeURIComponent(servico)}`

export function useConfiguracaoApi() {
  const { requisitarAutenticado: requisitar } = useAutenticacao()
  return {
    consultarDevMode: () => requisitar<{ devMode: boolean }>(`${base}/dev-mode`),
    alterarDevMode: (devMode: boolean) =>
      requisitar<{ devMode: boolean }>(`${base}/dev-mode`, { metodo: 'PUT', corpo: { devMode } }),
    listarServicos: () => requisitar<ServicoExterno[]>(servicos),
    consultarServico: (servico: string) => requisitar<ServicoExterno>(detalheServico(servico)),
    atualizarServico: (servico: string, valores: Record<string, string>) =>
      requisitar<ServicoExterno>(detalheServico(servico), {
        metodo: 'PUT',
        corpo: { valores },
      }),
  }
}
