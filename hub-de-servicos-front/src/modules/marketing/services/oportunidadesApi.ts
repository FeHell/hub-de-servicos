import { useAutenticacao } from '@/modules/autenticacao/stores/autenticacao'
import type {
  FiltrosOportunidades,
  OportunidadeDetalhe,
  OportunidadeListagem,
  PaginaOportunidades,
} from '../contratosOportunidades'

const base = '/admin/marketing/oportunidades'

export function useOportunidadesApi() {
  const { requisitarAutenticado: requisitar } = useAutenticacao()

  return {
    pesquisar(filtros: FiltrosOportunidades, pagina: number, tamanho = 20) {
      const consulta = new URLSearchParams({ pagina: String(pagina), tamanho: String(tamanho) })
      if (filtros.empresa.trim()) consulta.set('empresa', filtros.empresa.trim())
      if (filtros.vaga.trim()) consulta.set('vaga', filtros.vaga.trim())
      if (filtros.tipoServico) consulta.set('tipoServico', filtros.tipoServico)
      if (filtros.situacaoExecucao) consulta.set('situacaoExecucao', filtros.situacaoExecucao)
      if (filtros.modalidade) consulta.set('modalidade', filtros.modalidade)
      if (filtros.criadoDe) consulta.set('criadoDe', filtros.criadoDe)
      if (filtros.criadoAte) consulta.set('criadoAte', filtros.criadoAte)
      return requisitar<PaginaOportunidades<OportunidadeListagem>>(`${base}?${consulta}`)
    },
    consultar(id: string) {
      return requisitar<OportunidadeDetalhe>(`${base}/${encodeURIComponent(id)}`)
    },
    reprocessarBanner(id: string) {
      return requisitar<void>(`${base}/${encodeURIComponent(id)}/banner/reprocessar`, {
        metodo: 'POST',
      })
    },
    estornar(id: string) {
      return requisitar<OportunidadeDetalhe>(`${base}/${encodeURIComponent(id)}/estorno`, {
        metodo: 'POST',
      })
    },
  }
}
