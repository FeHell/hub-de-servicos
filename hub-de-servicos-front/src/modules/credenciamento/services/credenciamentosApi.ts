import { useAutenticacao } from '@/modules/autenticacao/stores/autenticacao'
import type {
  AmbienteStone,
  ConfirmacaoAlteracao,
  Credenciamento,
  CredenciamentoResumo,
  DadosCredenciamento,
  FiltrosCredenciamento,
  Pagina,
  RecebedorCredenciamento,
} from '../contratos'

const base = '/admin/credenciamentos'

export function useCredenciamentosApi() {
  const { requisitarAutenticado: requisitar } = useAutenticacao()

  return {
    listar(filtros: FiltrosCredenciamento, pagina: number) {
      const consulta = new URLSearchParams({ pagina: String(pagina), tamanho: '20' })
      if (filtros.nome.trim()) consulta.set('nome', filtros.nome.trim())
      if (filtros.telefone.trim()) consulta.set('telefone', filtros.telefone.trim())
      return requisitar<Pagina<CredenciamentoResumo>>(`${base}?${consulta}`)
    },
    consultar(id: string) {
      return requisitar<Credenciamento>(`${base}/${encodeURIComponent(id)}`)
    },
    atualizar(
      id: string,
      dados: DadosCredenciamento,
      versao: number,
      confirmacao?: ConfirmacaoAlteracao,
    ) {
      return requisitar<Credenciamento>(`${base}/${encodeURIComponent(id)}`, {
        metodo: 'PUT',
        corpo: dados,
        headers: {
          'X-Versao-Credenciamento': String(versao),
          ...(confirmacao ? { 'X-Confirmar-Alteracao-Credenciamento': confirmacao } : {}),
        },
      })
    },
    excluir(id: string, versao: number) {
      return requisitar<void>(`${base}/${encodeURIComponent(id)}`, {
        metodo: 'DELETE',
        headers: { 'X-Versao-Credenciamento': String(versao) },
      })
    },
    submeter(id: string, ambiente: AmbienteStone, versao: number, tentativa?: string) {
      return requisitar<RecebedorCredenciamento>(`${base}/${encodeURIComponent(id)}/submissao`, {
        metodo: 'POST',
        corpo: { ambiente, ...(tentativa ? { tentativa } : {}) },
        headers: { 'X-Versao-Credenciamento': String(versao) },
      })
    },
  }
}
