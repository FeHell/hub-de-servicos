import { useAutenticacao } from '@/modules/autenticacao/stores/autenticacao'
import type {
  DadosMensagemMarketing,
  DisparoPush,
  FiltrosMarketing,
  MensagemMarketing,
  Pagina,
} from '../contratos'

const base = '/admin/marketing/mensagens'

export function useMarketingApi() {
  const { requisitarAutenticado: requisitar } = useAutenticacao()

  return {
    listar(filtros: FiltrosMarketing, pagina: number, tamanho = 20) {
      const consulta = new URLSearchParams({ pagina: String(pagina), tamanho: String(tamanho) })
      if (filtros.texto.trim()) consulta.set('texto', filtros.texto.trim())
      if (filtros.publico) consulta.set('publico', filtros.publico)
      return requisitar<Pagina<MensagemMarketing>>(`${base}?${consulta}`)
    },
    consultar(id: string) {
      return requisitar<MensagemMarketing>(`${base}/${encodeURIComponent(id)}`)
    },
    criar(dados: DadosMensagemMarketing) {
      return requisitar<MensagemMarketing>(base, { metodo: 'POST', corpo: dados })
    },
    atualizar(id: string, dados: DadosMensagemMarketing) {
      return requisitar<MensagemMarketing>(`${base}/${encodeURIComponent(id)}`, {
        metodo: 'PUT',
        corpo: dados,
      })
    },
    disparar(id: string) {
      return requisitar<DisparoPush>(`${base}/${encodeURIComponent(id)}/disparos`, {
        metodo: 'POST',
      })
    },
    historico(id: string, pagina = 0, tamanho = 10) {
      const consulta = new URLSearchParams({ pagina: String(pagina), tamanho: String(tamanho) })
      return requisitar<Pagina<DisparoPush>>(
        `${base}/${encodeURIComponent(id)}/disparos?${consulta}`,
      )
    },
  }
}
