import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ErroApi } from '@/services/clienteHttp'
import type {
  FiltrosOportunidades,
  ModalidadeJornada,
  OportunidadeListagem,
  PaginaOportunidades,
  SituacaoExecucaoServico,
  TipoServicoContratado,
} from '../contratosOportunidades'
import { useOportunidadesApi } from '../services/oportunidadesApi'

const filtrosVazios: FiltrosOportunidades = {
  empresa: '',
  vaga: '',
  tipoServico: '',
  situacaoExecucao: '',
  modalidade: '',
  criadoDe: '',
  criadoAte: '',
}

const tiposServico: TipoServicoContratado[] = ['PUSH', 'BANNER']
const situacoesExecucao: SituacaoExecucaoServico[] = [
  'PENDENTE',
  'AGENDADO',
  'PROCESSANDO',
  'FALHA',
  'EXPIRADO',
  'EXECUTADO',
  'CANCELADO',
]
const modalidades: ModalidadeJornada[] = ['DATA_ESPECIFICA', 'INTERVALO_DATAS']

function dataIsoValida(valor: unknown): valor is string {
  if (typeof valor !== 'string' || !/^\d{4}-\d{2}-\d{2}$/.test(valor)) return false
  const [ano, mes, dia] = valor.split('-').map(Number)
  const data = new Date(Date.UTC(ano, mes - 1, dia))
  return (
    data.getUTCFullYear() === ano && data.getUTCMonth() === mes - 1 && data.getUTCDate() === dia
  )
}

export function validarPeriodo(filtros: Pick<FiltrosOportunidades, 'criadoDe' | 'criadoAte'>) {
  if (filtros.criadoDe && !dataIsoValida(filtros.criadoDe))
    return 'Informe uma data inicial válida.'
  if (filtros.criadoAte && !dataIsoValida(filtros.criadoAte))
    return 'Informe uma data final válida.'
  if (filtros.criadoDe && filtros.criadoAte && filtros.criadoDe > filtros.criadoAte) {
    return 'A data inicial do período não pode ser posterior à data final.'
  }
  return ''
}

export function usePesquisaOportunidades() {
  const rota = useRoute()
  const router = useRouter()
  const api = useOportunidadesApi()
  const filtros = reactive<FiltrosOportunidades>({ ...filtrosVazios })
  const dados = ref<PaginaOportunidades<OportunidadeListagem>>()
  const carregando = ref(true)
  const erro = ref('')
  const erroFormulario = ref('')
  let consultaAtual = 0

  const aplicados = computed<FiltrosOportunidades>(() => ({
    empresa: typeof rota.query.empresa === 'string' ? rota.query.empresa : '',
    vaga: typeof rota.query.vaga === 'string' ? rota.query.vaga : '',
    tipoServico: tiposServico.includes(rota.query.tipoServico as TipoServicoContratado)
      ? (rota.query.tipoServico as TipoServicoContratado)
      : '',
    situacaoExecucao: situacoesExecucao.includes(
      rota.query.situacaoExecucao as SituacaoExecucaoServico,
    )
      ? (rota.query.situacaoExecucao as SituacaoExecucaoServico)
      : '',
    modalidade: modalidades.includes(rota.query.modalidade as ModalidadeJornada)
      ? (rota.query.modalidade as ModalidadeJornada)
      : '',
    criadoDe: dataIsoValida(rota.query.criadoDe) ? rota.query.criadoDe : '',
    criadoAte: dataIsoValida(rota.query.criadoAte) ? rota.query.criadoAte : '',
  }))
  const paginaAtual = computed(() => {
    const pagina = Number(rota.query.pagina ?? 0)
    return Number.isInteger(pagina) && pagina >= 0 && pagina <= 2147483647 ? pagina : 0
  })
  const paginas = computed(() =>
    dados.value ? Math.max(1, Math.ceil(dados.value.total / dados.value.tamanho)) : 1,
  )

  async function carregar() {
    const consulta = ++consultaAtual
    carregando.value = true
    erro.value = ''
    try {
      const resposta = await api.pesquisar(aplicados.value, paginaAtual.value)
      if (consulta !== consultaAtual || rota.name !== 'marketing-oportunidades') return
      const ultima = Math.max(0, Math.ceil(resposta.total / resposta.tamanho) - 1)
      if (resposta.pagina > ultima) {
        await navegar(aplicados.value, ultima)
        return
      }
      dados.value = resposta
    } catch (falha) {
      if (consulta === consultaAtual) {
        erro.value =
          falha instanceof ErroApi
            ? falha.message
            : 'Não foi possível consultar as oportunidades de trabalho.'
      }
    } finally {
      if (consulta === consultaAtual) carregando.value = false
    }
  }

  async function navegar(consulta: FiltrosOportunidades, pagina = 0) {
    const validacao = validarPeriodo(consulta)
    erroFormulario.value = validacao
    if (validacao) return
    const destino = {
      name: 'marketing-oportunidades',
      query: {
        empresa: consulta.empresa.trim() || undefined,
        vaga: consulta.vaga.trim() || undefined,
        tipoServico: consulta.tipoServico || undefined,
        situacaoExecucao: consulta.situacaoExecucao || undefined,
        modalidade: consulta.modalidade || undefined,
        criadoDe: consulta.criadoDe || undefined,
        criadoAte: consulta.criadoAte || undefined,
        pagina: pagina ? String(pagina) : undefined,
      },
    }
    if (router.resolve(destino).fullPath === rota.fullPath) {
      Object.assign(filtros, aplicados.value)
      await carregar()
    } else {
      await router.replace(destino)
    }
  }

  watch(
    () => rota.fullPath,
    () => {
      if (rota.name !== 'marketing-oportunidades') return
      Object.assign(filtros, aplicados.value)
      erroFormulario.value = ''
      void carregar()
    },
    { immediate: true },
  )

  return {
    filtros,
    dados,
    carregando,
    erro,
    erroFormulario,
    paginas,
    paginaAtual,
    carregar,
    pesquisar: () => navegar({ ...filtros }),
    limpar: () => {
      erroFormulario.value = ''
      return navegar({ ...filtrosVazios })
    },
    mudarPagina: (pagina: number) => navegar({ ...aplicados.value }, pagina),
  }
}
