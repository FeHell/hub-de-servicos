import { flushPromises, mount } from '@vue/test-utils'
import { describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'
import { ErroApi } from '@/services/clienteHttp'
import { gruposMenu } from '@/app/router/menu'
import type {
  FiltrosOportunidades,
  OportunidadeListagem,
  PaginaOportunidades,
} from '../contratosOportunidades'
import { useOportunidadesApi } from '../services/oportunidadesApi'
import OportunidadesPesquisa from './OportunidadesPesquisa.vue'

vi.mock('../services/oportunidadesApi', () => ({ useOportunidadesApi: vi.fn() }))

const oportunidade: OportunidadeListagem = {
  id: '11111111-1111-4111-8111-111111111111',
  criadoEm: '2026-12-15T02:00:00Z',
  empresa: {
    id: '22222222-2222-4222-8222-222222222222',
    nome: 'Padaria Alpha',
    login: 'padaria-alpha',
    email: 'alpha@example.test',
  },
  vagas: ['GARCOM', 'COZINHEIRO'],
  quantidadeJornadas: 2,
  modalidadesJornada: ['DATA_ESPECIFICA', 'INTERVALO_DATAS'],
  quantidadePush: 2,
  quantidadeBanner: 1,
  valorTotalCentavos: 2700,
  situacaoExecucao: 'MISTA',
}

function pagina(total = 45, paginaAtual = 1): PaginaOportunidades<OportunidadeListagem> {
  return { itens: [oportunidade], pagina: paginaAtual, tamanho: 20, total }
}

function prepararApi(pesquisar = vi.fn().mockResolvedValue(pagina())) {
  const consultar = vi.fn()
  vi.mocked(useOportunidadesApi).mockReturnValue({
    pesquisar,
    consultar,
  } as unknown as ReturnType<typeof useOportunidadesApi>)
  return { pesquisar, consultar }
}

async function montar(rotaInicial: string) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      {
        path: '/marketing/oportunidades',
        name: 'marketing-oportunidades',
        component: OportunidadesPesquisa,
      },
      {
        path: '/marketing/oportunidades/:id',
        name: 'marketing-oportunidade-detalhe',
        component: { template: '<p>Detalhe</p>' },
      },
    ],
  })
  await router.push(rotaInicial)
  await router.isReady()
  const tela = mount(OportunidadesPesquisa, { global: { plugins: [router] } })
  await flushPromises()
  return { tela, router }
}

function promiseControlada<T>() {
  let resolver!: (valor: T) => void
  const promessa = new Promise<T>((resolve) => {
    resolver = resolve
  })
  return { promessa, resolver }
}

describe('pesquisa administrativa de oportunidades de trabalho', () => {
  it('registra o submenu e a rota interna no grupo Marketing com a permissão administrativa', () => {
    const marketing = gruposMenu.find((grupo) => grupo.id === 'marketing')
    const tela = marketing?.telas.find((item) => item.nome === 'marketing-oportunidades')
    expect(tela).toMatchObject({
      titulo: 'Oportunidades de trabalho',
      permissao: 'PLATAFORMA_ADMINISTRAR',
    })
    expect(tela?.internas?.map((rota) => rota.nome)).toContain('marketing-oportunidade-detalhe')
  })

  it('carrega filtros da URL, preserva página e navega para próxima e anterior', async () => {
    const { pesquisar } = prepararApi()
    const { tela, router } = await montar(
      '/marketing/oportunidades?empresa=Alpha&vaga=gar&tipoServico=PUSH&situacaoExecucao=EXECUTADO&modalidade=DATA_ESPECIFICA&criadoDe=2026-12-01&criadoAte=2026-12-15&pagina=1',
    )

    expect(pesquisar).toHaveBeenCalledWith(
      {
        empresa: 'Alpha',
        vaga: 'gar',
        tipoServico: 'PUSH',
        situacaoExecucao: 'EXECUTADO',
        modalidade: 'DATA_ESPECIFICA',
        criadoDe: '2026-12-01',
        criadoAte: '2026-12-15',
      },
      1,
    )
    expect(tela.get<HTMLInputElement>('#oportunidade-filtro-empresa').element.value).toBe('Alpha')
    expect(tela.get<HTMLSelectElement>('#oportunidade-filtro-tipo-servico').element.value).toBe(
      'PUSH',
    )
    expect(tela.text()).toContain('45 oportunidades')
    expect(tela.text()).toContain('Página 2 de 3')
    expect(tela.text()).toContain('Padaria Alpha')
    expect(tela.text()).toContain('GARCOM, COZINHEIRO')
    expect(tela.text()).toContain('2 jornadas')
    expect(tela.text()).toContain('Data específica, Intervalo de datas')
    expect(tela.text()).toContain('2 push')
    expect(tela.text()).toContain('1 banner')
    expect(tela.text()).toContain('Mista')
    expect(tela.text()).toContain('14/12/2026, 23:00')

    const link = tela.get<HTMLAnchorElement>('a.acao')
    expect(link.attributes('href')).toContain('empresa=Alpha')
    expect(link.attributes('href')).toContain('pagina=1')

    const botoes = tela.findAll('.paginacao button')
    await botoes[1]?.trigger('click')
    await flushPromises()
    expect(router.currentRoute.value.query.pagina).toBe('2')
    expect(pesquisar).toHaveBeenLastCalledWith(expect.any(Object), 2)

    await tela.findAll('.paginacao button')[0]?.trigger('click')
    await flushPromises()
    expect(router.currentRoute.value.query.pagina).toBe('1')
    expect(pesquisar).toHaveBeenLastCalledWith(expect.any(Object), 1)
  })

  it('rejeita período invertido sem consultar e aplica filtros válidos reiniciando a página', async () => {
    const { pesquisar } = prepararApi()
    const { tela, router } = await montar('/marketing/oportunidades?pagina=1')
    const chamadasIniciais = pesquisar.mock.calls.length

    await tela.get('#oportunidade-filtro-criado-de').setValue('2026-12-16')
    await tela.get('#oportunidade-filtro-criado-ate').setValue('2026-12-15')
    await tela.get('form').trigger('submit')
    await flushPromises()
    expect(tela.text()).toContain('A data inicial do período não pode ser posterior à data final.')
    expect(pesquisar).toHaveBeenCalledTimes(chamadasIniciais)
    expect(router.currentRoute.value.query.pagina).toBe('1')

    await tela.get('#oportunidade-filtro-criado-de').setValue('2026-12-01')
    await tela.get('#oportunidade-filtro-empresa').setValue('  Beta  ')
    await tela.get('#oportunidade-filtro-situacao').setValue('PENDENTE')
    await tela.get('form').trigger('submit')
    await flushPromises()
    expect(router.currentRoute.value.query).toMatchObject({
      empresa: 'Beta',
      criadoDe: '2026-12-01',
      criadoAte: '2026-12-15',
      situacaoExecucao: 'PENDENTE',
    })
    expect(router.currentRoute.value.query.pagina).toBeUndefined()
    const ultimaChamada = pesquisar.mock.calls.at(-1)?.[0] as FiltrosOportunidades
    expect(ultimaChamada.empresa).toBe('Beta')
    expect(pesquisar.mock.calls.at(-1)?.[1]).toBe(0)

    await tela.findAll('.filtros__acoes button')[0]?.trigger('click')
    await flushPromises()
    expect(router.currentRoute.value.query).toEqual({})
    expect(pesquisar).toHaveBeenLastCalledWith(
      {
        empresa: '',
        vaga: '',
        tipoServico: '',
        situacaoExecucao: '',
        modalidade: '',
        criadoDe: '',
        criadoAte: '',
      },
      0,
    )
  })

  it('protege contra resposta fora de ordem e exibe erro recuperável', async () => {
    const primeira = promiseControlada<PaginaOportunidades<OportunidadeListagem>>()
    const segunda = promiseControlada<PaginaOportunidades<OportunidadeListagem>>()
    const pesquisar = vi
      .fn()
      .mockReturnValueOnce(primeira.promessa)
      .mockReturnValueOnce(segunda.promessa)
      .mockRejectedValueOnce(new ErroApi('Falha ao consultar oportunidades.', 500))
    prepararApi(pesquisar)
    const { tela, router } = await montar('/marketing/oportunidades')

    await router.replace({ name: 'marketing-oportunidades', query: { empresa: 'Beta' } })
    segunda.resolver({
      ...pagina(21, 0),
      itens: [{ ...oportunidade, empresa: { ...oportunidade.empresa, nome: 'Oficina Beta' } }],
    })
    await flushPromises()
    primeira.resolver({
      ...pagina(21, 0),
      itens: [{ ...oportunidade, empresa: { ...oportunidade.empresa, nome: 'Padaria Alpha' } }],
    })
    await flushPromises()
    expect(tela.text()).toContain('Oficina Beta')
    expect(tela.text()).not.toContain('Padaria Alpha')

    await tela.findAll('.filtros__acoes button')[0]?.trigger('click')
    await flushPromises()
    expect(tela.get('[role="alert"]').text()).toBe('Falha ao consultar oportunidades.')
    expect(tela.text()).toContain('Tentar novamente')
  })
})
