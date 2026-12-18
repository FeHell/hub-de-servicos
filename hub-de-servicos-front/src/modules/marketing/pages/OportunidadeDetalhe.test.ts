import { flushPromises, mount } from '@vue/test-utils'
import { describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'
import { ErroApi } from '@/services/clienteHttp'
import type { OportunidadeDetalhe as DadosOportunidade } from '../contratosOportunidades'
import { useOportunidadesApi } from '../services/oportunidadesApi'
import OportunidadeDetalhe from './OportunidadeDetalhe.vue'

vi.mock('../services/oportunidadesApi', () => ({ useOportunidadesApi: vi.fn() }))

const detalheBase: DadosOportunidade = {
  id: '11111111-1111-4111-8111-111111111111',
  criadoEm: '2026-12-15T02:00:00Z',
  atualizadoEm: '2026-12-15T02:05:00Z',
  empresa: {
    id: '22222222-2222-4222-8222-222222222222',
    nome: 'Padaria Alpha',
    login: 'padaria-alpha',
    email: 'alpha@example.test',
    telefone: '+5534999999999',
  },
  aplicacao: {
    id: '33333333-3333-4333-8333-333333333333',
    slug: 'hub-de-servicos-app',
    nome: 'Hub de Serviços Mobile',
  },
  vagas: [
    { rotulo: 'GARCOM', personalizada: false },
    { rotulo: 'Cuidador', personalizada: true },
  ],
  localizacao: {
    latitude: -23.55052,
    longitude: -46.633308,
    rotulo: 'Centro, São Paulo - SP',
  },
  jornadas: [
    {
      id: '44444444-4444-4444-8444-444444444444',
      modalidade: 'DATA_ESPECIFICA',
      dataInicio: '2027-01-10',
      dataFim: null,
      horaInicio: '10:00:00',
      horaFim: '12:00:00',
      criadoEm: '2026-12-15T02:00:00Z',
    },
    {
      id: '55555555-5555-4555-8555-555555555555',
      modalidade: 'INTERVALO_DATAS',
      dataInicio: '2027-01-11',
      dataFim: '2027-01-13',
      horaInicio: '18:00:00',
      horaFim: '23:00:00',
      criadoEm: '2026-12-15T02:00:00Z',
    },
  ],
  servicos: [
    {
      id: '66666666-6666-4666-8666-666666666666',
      tipoServico: 'PUSH',
      sequencia: 1,
      inicioEm: '2027-01-10T12:00:00Z',
      fimEm: null,
      valorCentavos: 500,
      situacaoPagamento: 'PAGO',
      situacaoExecucao: 'PENDENTE',
      criadoEm: '2026-12-15T02:00:00Z',
      atualizadoEm: '2026-12-15T02:00:00Z',
    },
    {
      id: '77777777-7777-4777-8777-777777777777',
      tipoServico: 'BANNER',
      sequencia: 1,
      inicioEm: '2027-02-01T12:00:00Z',
      fimEm: '2027-02-02T12:00:00Z',
      valorCentavos: 700,
      situacaoPagamento: 'PAGO',
      situacaoExecucao: 'AGENDADO',
      criadoEm: '2026-12-15T02:00:00Z',
      atualizadoEm: '2026-12-15T02:00:00Z',
    },
  ],
  pagamento: {
    forma: 'CARTAO',
    id: '88888888-8888-4888-8888-888888888888',
    ambiente: 'DEV',
    status: 'PAGO',
    valorCentavos: 1200,
    precoPushCentavos: 500,
    precoBannerCentavos: 700,
    idRecebedorPlataforma: 're_plataforma',
    mensagem: 'Pagamento aprovado.',
    criadoEm: '2026-12-15T02:00:00Z',
    atualizadoEm: '2026-12-15T02:05:00Z',
    cartao: {
      idCustomerPagarme: 'cus_cliente',
      idCartaoPagarme: 'card_cartao',
      bandeira: 'visa',
      ultimosQuatro: '4242',
      idPedidoPagarme: 'or_card_123',
      statusPedidoPagarme: 'paid',
    },
    pix: null,
  },
}

async function montar(
  consultar = vi.fn().mockResolvedValue(detalheBase),
  estornar = vi.fn().mockResolvedValue(detalheBase),
  reprocessarBanner = vi.fn(),
) {
  vi.mocked(useOportunidadesApi).mockReturnValue({
    pesquisar: vi.fn(),
    reprocessarBanner,
    consultar,
    estornar,
  } as unknown as ReturnType<typeof useOportunidadesApi>)
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      {
        path: '/marketing/oportunidades',
        name: 'marketing-oportunidades',
        component: { template: '<p>Pesquisa</p>' },
      },
      {
        path: '/marketing/oportunidades/:id',
        name: 'marketing-oportunidade-detalhe',
        component: OportunidadeDetalhe,
      },
    ],
  })
  await router.push({
    name: 'marketing-oportunidade-detalhe',
    params: { id: detalheBase.id },
    query: { empresa: 'Alpha', pagina: '1' },
  })
  await router.isReady()
  const tela = mount(OportunidadeDetalhe, {
    global: {
      plugins: [router],
      stubs: { DialogoBase: { template: '<section role="dialog"><slot /></section>' } },
    },
  })
  await flushPromises()
  return { tela, router, consultar, estornar }
}

describe('detalhe administrativo da oportunidade de trabalho', () => {
  it('exibe o fim de cada período do banner em Brasília e sua duração real, inclusive no dia seguinte', async () => {
    const detalhe = structuredClone(detalheBase)
    const banner = detalhe.servicos.find((s) => s.tipoServico === 'BANNER')!
    banner.inicioEm = '2026-12-18T11:09:00Z'
    banner.fimEm = '2026-12-18T21:09:00Z'
    detalhe.servicos.push({
      ...banner,
      id: '77777777-7777-4777-8777-777777777778',
      sequencia: 2,
      inicioEm: banner.fimEm,
      fimEm: '2026-12-19T04:09:00Z',
    })
    const { tela } = await montar(vi.fn().mockResolvedValue(detalhe))
    const inicios = tela.findAll('[data-rotulo="Início do agendamento"]')
    const fins = tela.findAll('[data-rotulo="Fim do agendamento"]')
    expect(inicios[1]!.text()).toContain('08:09')
    expect(fins[0]!.text()).toBe('—')
    expect(fins[1]!.text()).toContain('18:09')
    expect(fins[1]!.text()).toContain('10 horas')
    expect(fins[2]!.text()).toContain('19/12/2026')
    expect(fins[2]!.text()).toContain('01:09')
    expect(fins[2]!.text()).toContain('7 horas')
  })
  it('reagenda apenas o banner com falha mediante confirmação e sem estornar', async () => {
    const detalhe = structuredClone(detalheBase)
    const banner = detalhe.servicos.find((s) => s.tipoServico === 'BANNER')!
    banner.situacaoExecucao = 'FALHA'
    banner.motivoExecucao = 'HCTI_RESULTADO_INCERTO'
    const enviar = vi.fn().mockResolvedValue(undefined)
    const consultar = vi.fn().mockResolvedValueOnce(detalhe).mockResolvedValue(detalheBase)
    const { tela, estornar } = await montar(consultar, vi.fn(), enviar)
    expect(tela.text()).toContain('HCTI_RESULTADO_INCERTO')
    await tela
      .findAll('button')
      .find((b) => b.text() === 'Reprocessar banner')!
      .trigger('click')
    expect(enviar).not.toHaveBeenCalled()
    await tela
      .findAll('button')
      .find((b) => b.text() === 'Confirmar geração')!
      .trigger('click')
    await flushPromises()
    expect(enviar).toHaveBeenCalledExactlyOnceWith(detalhe.id)
    expect(estornar).not.toHaveBeenCalled()
    expect(tela.text()).toContain('reenviado à fila')
    expect(tela.text()).not.toContain('Reprocessar banner')
  })
  it('exibe todos os dados persistidos do fluxo de cartão sem JSON bruto e preserva a volta', async () => {
    const { tela, router, consultar } = await montar()

    expect(consultar).toHaveBeenCalledWith(detalheBase.id)
    const texto = tela.text().replace(/\u00a0/g, ' ')
    expect(texto).toContain(detalheBase.id)
    expect(texto).toContain('Padaria Alpha')
    expect(texto).toContain('padaria-alpha')
    expect(texto).toContain('alpha@example.test')
    expect(texto).toContain('+5534999999999')
    expect(texto).toContain('hub-de-servicos-app')
    expect(texto).toContain('GARCOM')
    expect(texto).toContain('Cuidador')
    expect(texto).toContain('Personalizada')
    expect(texto).toContain('Centro, São Paulo - SP')
    expect(texto).toContain('-23,55052')
    expect(texto).toContain('-46,633308')
    expect(texto).toContain('Data específica')
    expect(texto).toContain('Intervalo de datas')
    expect(texto).toContain('10/01/2027')
    expect(texto).toContain('13/01/2027')
    expect(texto).toContain('10:00')
    expect(texto).toContain('18:00')
    expect(texto).toContain('Push')
    expect(texto).toContain('Banner')
    expect(texto).toContain('R$ 5,00')
    expect(texto).toContain('R$ 7,00')
    expect(texto).toContain('Pago')
    expect(texto).toContain('Pendente')
    expect(texto).toContain('Agendado')
    expect(texto).toContain('Cartão')
    expect(texto).toContain('cus_cliente')
    expect(texto).toContain('card_cartao')
    expect(texto).toContain('visa')
    expect(texto).toContain('4242')
    expect(texto).toContain('or_card_123')
    expect(texto).toContain('Dados do cartão')
    expect(texto).not.toContain('Dados do PIX')
    expect(texto).not.toContain('dados_anuncio')
    expect(texto).not.toContain('dadosAnuncio')
    // 15/12/2026 02:00 UTC corresponde a 14/12/2026 23:00 em America/Sao_Paulo.
    expect(texto).toContain('14/12/2026, 23:00')

    await tela
      .findAll('button')
      .find((botao) => botao.text().includes('Voltar'))
      ?.trigger('click')
    await flushPromises()
    expect(router.currentRoute.value.name).toBe('marketing-oportunidades')
    expect(router.currentRoute.value.query).toEqual({ empresa: 'Alpha', pagina: '1' })
  })

  it('exibe os dados do PIX com QR e código recolhidos', async () => {
    const detalhePix: DadosOportunidade = {
      ...detalheBase,
      pagamento: {
        ...detalheBase.pagamento,
        forma: 'PIX',
        id: '99999999-9999-4999-8999-999999999999',
        cartao: null,
        pix: {
          idPedidoPagarme: 'or_pix_1',
          idCobrancaPagarme: 'ch_pix_1',
          idTransacaoPagarme: 'tran_pix_1',
          endToEndId: 'E12345678',
          statusPedidoPagarme: 'paid',
          statusCobrancaPagarme: 'paid',
          expiraEm: '2026-12-15T03:00:00Z',
          qrCode: '000201pix-copia-e-cola',
          qrCodeUrl: 'https://pix.example/qr',
          ultimoEventoId: 'evt_42',
        },
      },
    }
    const { tela } = await montar(vi.fn().mockResolvedValue(detalhePix))

    const texto = tela.text()
    expect(texto).toContain('PIX')
    expect(texto).toContain('or_pix_1')
    expect(texto).toContain('ch_pix_1')
    expect(texto).toContain('tran_pix_1')
    expect(texto).toContain('E12345678')
    expect(texto).toContain('https://pix.example/qr')
    expect(texto).toContain('evt_42')
    expect(texto).not.toContain('Dados do cartão')
    const recolhivel = tela.get('details.recolhivel')
    expect(recolhivel.find('summary').text()).toContain('QR Code e código copia e cola do PIX')
    expect((recolhivel.element as HTMLDetailsElement).open).toBe(false)
    expect(recolhivel.text()).toContain('000201pix-copia-e-cola')
  })

  it('estorna o pagamento PAGO após confirmação e atualiza o detalhe', async () => {
    const detalheEstornado: DadosOportunidade = {
      ...detalheBase,
      servicos: detalheBase.servicos.map((servico) => ({
        ...servico,
        situacaoPagamento: 'ESTORNADO' as const,
      })),
      pagamento: { ...detalheBase.pagamento, status: 'ESTORNADO', mensagem: 'Estornado.' },
    }
    const estornar = vi.fn().mockResolvedValue(detalheEstornado)
    const { tela } = await montar(vi.fn().mockResolvedValue(detalheBase), estornar)

    const botaoEstornar = tela
      .findAll('button')
      .find((botao) => botao.text().includes('Estornar pagamento'))
    expect(botaoEstornar).toBeDefined()
    await botaoEstornar?.trigger('click')
    await flushPromises()
    expect(
      tela
        .get('[role="dialog"]')
        .text()
        .replace(/\u00a0/g, ' '),
    ).toContain('R$ 12,00')
    expect(tela.get('[role="dialog"]').text()).toContain('não pode ser desfeita')

    await tela
      .findAll('button')
      .find((botao) => botao.text().includes('Confirmar estorno'))
      ?.trigger('click')
    await flushPromises()

    expect(estornar).toHaveBeenCalledWith(detalheBase.id)
    expect(tela.find('[role="dialog"]').exists()).toBe(false)
    expect(
      tela.findAll('button').some((botao) => botao.text().includes('Estornar pagamento')),
    ).toBe(false)
    expect(tela.text()).toContain('Estornado')
  })

  it('mantém o diálogo aberto com erro quando o estorno falha', async () => {
    const estornar = vi
      .fn()
      .mockRejectedValue(new ErroApi('Não foi possível estornar o pagamento no provedor.', 502))
    const { tela } = await montar(vi.fn().mockResolvedValue(detalheBase), estornar)

    await tela
      .findAll('button')
      .find((botao) => botao.text().includes('Estornar pagamento'))
      ?.trigger('click')
    await flushPromises()
    await tela
      .findAll('button')
      .find((botao) => botao.text().includes('Confirmar estorno'))
      ?.trigger('click')
    await flushPromises()

    expect(estornar).toHaveBeenCalledWith(detalheBase.id)
    expect(tela.get('[role="alert"]').text()).toBe(
      'Não foi possível estornar o pagamento no provedor.',
    )
    expect(tela.find('[role="dialog"]').exists()).toBe(true)
  })

  it('não oferece estorno quando o pagamento não está PAGO', async () => {
    const detalhePendente: DadosOportunidade = {
      ...detalheBase,
      servicos: detalheBase.servicos.map((servico) => ({
        ...servico,
        situacaoPagamento: 'PENDENTE' as const,
      })),
      pagamento: { ...detalheBase.pagamento, status: 'PENDENTE' },
    }
    const estornar = vi.fn().mockResolvedValue(detalhePendente)
    const { tela } = await montar(vi.fn().mockResolvedValue(detalhePendente), estornar)

    expect(
      tela.findAll('button').some((botao) => botao.text().includes('Estornar pagamento')),
    ).toBe(false)
    expect(tela.text()).toContain('Pendente')
    expect(estornar).not.toHaveBeenCalled()
  })

  it('mostra erro recuperável quando o detalhe não é carregado', async () => {
    const consultar = vi
      .fn()
      .mockRejectedValueOnce(new ErroApi('Oportunidade de trabalho não encontrada.', 404))
      .mockResolvedValueOnce(detalheBase)
    const { tela } = await montar(consultar)

    expect(tela.get('[role="alert"]').text()).toBe('Oportunidade de trabalho não encontrada.')
    await tela
      .findAll('button')
      .find((botao) => botao.text().includes('Tentar novamente'))
      ?.trigger('click')
    await flushPromises()
    expect(tela.text()).toContain('Detalhe da oportunidade')
    expect(tela.text()).toContain('Padaria Alpha')
  })
})
