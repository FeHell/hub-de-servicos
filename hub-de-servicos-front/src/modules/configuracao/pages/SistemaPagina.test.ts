import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ErroApi } from '@/services/clienteHttp'
import { useConfiguracaoApi } from '../services/configuracaoApi'
import SistemaPagina from './SistemaPagina.vue'

vi.mock('../services/configuracaoApi', () => ({
  useConfiguracaoApi: vi.fn(),
}))

const consultarDevMode = vi.fn()
const alterarDevMode = vi.fn()
const consultarMonitorServicos = vi.fn()
const alterarMonitorServicos = vi.fn()
const consultarParametrosAnuncio = vi.fn()
const atualizarParametrosAnuncio = vi.fn()
const listarServicos = vi.fn()
const consultarCreditosHcti = vi.fn()
const consultarServico = vi.fn()
const atualizarServico = vi.fn()
const consultarContaRecebimento = vi.fn()
const consultarMunicipios = vi.fn().mockResolvedValue([])
const salvarContaRecebimento = vi.fn()
const consultarAndamentoContaRecebimento = vi.fn()
const excluirContaRecebimento = vi.fn()
const stone = (chave?: string) => ({
  servico: 'STONE',
  configuracoes: [
    {
      chave: 'stone.dev.secretKey',
      sensivel: true,
      configurada: !!chave,
      valor: chave,
      status: 'ATIVO',
    },
  ],
})

beforeEach(() => {
  vi.resetAllMocks()
  consultarDevMode.mockResolvedValue({ devMode: true })
  alterarDevMode.mockResolvedValue({ devMode: false })
  consultarMonitorServicos.mockResolvedValue({ ativo: false })
  alterarMonitorServicos.mockResolvedValue({ ativo: true })
  consultarParametrosAnuncio.mockResolvedValue({
    precoPushPorData: 10,
    precoBannerPorPeriodo: 5,
    horasPorPeriodoBanner: 10,
    maximoPeriodosBanner: 12,
  })
  atualizarParametrosAnuncio.mockImplementation(async (dados) => dados)
  listarServicos.mockResolvedValue([stone()])
  consultarServico.mockResolvedValue(stone())
  consultarContaRecebimento.mockImplementation(async (ambiente: 'DEV' | 'PROD') => ({
    ambiente,
    situacao: 'NAO_CADASTRADO',
    statusProvedor: null,
    erro: null,
    camposRecusados: [],
    idRecebedor: null,
    atualizadoEm: null,
    aprovada: false,
    dados: null,
  }))
  salvarContaRecebimento.mockReset()
  consultarAndamentoContaRecebimento.mockReset()
  excluirContaRecebimento.mockReset()
  vi.mocked(useConfiguracaoApi).mockReturnValue({
    consultarDevMode,
    alterarDevMode,
    consultarMonitorServicos,
    alterarMonitorServicos,
    consultarParametrosAnuncio,
    atualizarParametrosAnuncio,
    listarServicos,
    consultarCreditosHcti,
    consultarServico,
    atualizarServico,
    consultarContaRecebimento,
    consultarMunicipios,
    salvarContaRecebimento,
    consultarAndamentoContaRecebimento,
    excluirContaRecebimento,
  })
})

describe('HTML/CSS to Image', () => {
  const codigo = 'HTML_CSS_TO_IMAGE'
  const botao = '[aria-label="Testar conexão e consultar créditos em DEV"]'
  const form = '[aria-labelledby="servico-html-css-to-image"]'

  async function abrir(ativado = true) {
    const dados: Record<string, string> = {}
    for (const ambiente of ['dev', 'prod']) {
      const ativo = ativado && ambiente === 'dev'
      dados[`hcti.${ambiente}.enabled`] = String(ativo)
      dados[`hcti.${ambiente}.apiId`] = ativo ? 'id-dev' : ''
      dados[`hcti.${ambiente}.apiKey`] = ativo ? 'salva' : ''
      dados[`hcti.${ambiente}.creditLimit`] = ativo ? '50' : ''
    }
    const detalhe = () => ({
      servico: codigo,
      configuracoes: Object.entries(dados).map(([chave, valor]) => ({
        chave,
        valor: chave.endsWith('.apiKey') ? undefined : valor,
        configurada: !!valor,
        sensivel: chave.endsWith('.apiKey'),
        status: 'ATIVO',
      })),
    })
    listarServicos.mockResolvedValue([detalhe()])
    consultarServico.mockImplementation(async () => detalhe())
    atualizarServico.mockImplementation(async (_, valores) => {
      Object.assign(dados, valores)
      return detalhe()
    })
    const pagina = mount(SistemaPagina)
    await flushPromises()
    return pagina.get(form)
  }

  it('valida ativação, mantém os dados se falhar e preserva a chave já salva', async () => {
    const tela = await abrir(false)
    expect(tela.find(botao).exists()).toBe(false)
    const segredo = tela.get('#servico-hcti-dev-apikey')
    expect(segredo.attributes('type')).toBe('password')
    await tela.get('#servico-hcti-dev-enabled').setValue('true')
    expect(segredo.attributes('aria-invalid')).toBe('true')
    await tela.get('#servico-hcti-dev-apiid').setValue('id-teste')
    await segredo.setValue('chave-teste')
    await tela.get('#servico-hcti-dev-creditlimit').setValue('0')
    expect(tela.get('[type=submit]').attributes('disabled')).toBeDefined()
    await tela.get('#servico-hcti-dev-creditlimit').setValue('50')
    atualizarServico.mockRejectedValueOnce(new ErroApi('segredo', 503))
    await tela.trigger('submit')
    await flushPromises()
    expect(tela.text()).toContain('chave mestra')
    expect((segredo.element as HTMLInputElement).value).toBe('chave-teste')
    await tela.trigger('submit')
    await flushPromises()
    expect(atualizarServico).toHaveBeenLastCalledWith(codigo, {
      'hcti.dev.apiId': 'id-teste',
      'hcti.dev.apiKey': 'chave-teste',
      'hcti.dev.enabled': 'true',
      'hcti.dev.creditLimit': '50',
    })
    expect((tela.get('#servico-hcti-dev-apikey').element as HTMLInputElement).value).toBe('')
    expect(tela.find(botao).exists()).toBe(true)
    await tela.get('#servico-hcti-dev-creditlimit').setValue('1000')
    await tela.trigger('submit')
    await flushPromises()
    expect(atualizarServico).toHaveBeenLastCalledWith(codigo, { 'hcti.dev.creditLimit': '1000' })
    expect(consultarCreditosHcti).not.toHaveBeenCalled()
  })

  it('mostra erro e permite repetir a consulta com consumo zero e sem cota', async () => {
    const tela = await abrir()
    consultarCreditosHcti
      .mockRejectedValueOnce(new ErroApi('Confira usage:read.', 502))
      .mockResolvedValueOnce({
        consumidos: 0,
        cota: null,
        disponiveis: null,
        inicio: null,
        fim: null,
      })
    await tela.get(botao).trigger('click')
    await flushPromises()
    expect(tela.get('[role=alert]').text()).toContain('Confira usage:read.')
    await tela.get(botao).trigger('click')
    await flushPromises()
    expect(consultarCreditosHcti).toHaveBeenLastCalledWith('DEV')
    expect(tela.get('dd').text()).toBe('0')
    expect(tela.text()).toContain('Indisponível')
    expect(tela.find('[role=alert]').exists()).toBe(false)
    expect(alterarDevMode).not.toHaveBeenCalled()
  })

  it('descarta a consulta anterior se o usuário mudar e reverter o API ID', async () => {
    const tela = await abrir()
    let concluir!: (dados: unknown) => void
    consultarCreditosHcti.mockImplementationOnce(
      () =>
        new Promise((resolver) => {
          concluir = resolver
        }),
    )
    await tela.get(botao).trigger('click')
    expect(tela.get(botao).attributes('disabled')).toBeDefined()
    await tela.get('#servico-hcti-dev-apiid').setValue('alterado')
    expect(tela.find(botao).exists()).toBe(false)
    await tela.get('#servico-hcti-dev-apiid').setValue('id-dev')
    concluir({ consumidos: 7, cota: 50, disponiveis: 43 })
    await flushPromises()
    expect(tela.text()).not.toContain('Conexão confirmada')
    expect(tela.find(botao).exists()).toBe(true)
  })

  it('consulta PROD separadamente e distingue ciclo ausente de saldo esgotado', async () => {
    const tela = await abrir()
    await tela.get('#servico-hcti-prod-apiid').setValue('id-prod')
    await tela.get('#servico-hcti-prod-apikey').setValue('teste-prod')
    await tela.get('#servico-hcti-prod-enabled').setValue('true')
    await tela.trigger('submit')
    await flushPromises()
    consultarCreditosHcti
      .mockResolvedValueOnce({ consumidos: null, cota: null, disponiveis: null })
      .mockResolvedValueOnce({
        consumidos: 52,
        cota: 50,
        disponiveis: 0,
        inicio: '2026-12-01T00:00:00Z',
        fim: null,
      })
    await tela.get('[aria-label="Testar conexão e consultar créditos em PROD"]').trigger('click')
    await flushPromises()
    expect(consultarCreditosHcti).toHaveBeenLastCalledWith('PROD')
    expect(tela.text()).toContain('ainda não informou')
    await tela.get(botao).trigger('click')
    await flushPromises()
    expect(tela.text()).toContain('atingiu a cota')
    expect(tela.text()).toContain('01/12/2026')
    expect(tela.findAll('dd').map((el) => el.text())).toEqual(['52', '0'])
    expect(alterarDevMode).not.toHaveBeenCalled()
  })
})

it('edita e recarrega a configuração do Firebase Android por ambiente', async () => {
  const codigo = 'FIREBASE_ANDROID'
  const projetoDev = 'firebase.android.dev.projectId'
  const projetoProd = 'firebase.android.prod.projectId'
  const envioProd = 'firebase.android.prod.enabled'
  const valores: Record<string, string> = {
    [projetoDev]: 'hub-servicos-99932',
    'firebase.android.dev.enabled': 'false',
    [projetoProd]: '',
    [envioProd]: 'false',
  }
  const firebase = () => ({
    servico: codigo,
    configuracoes: Object.entries(valores).map(([chave, valor]) => ({
      chave,
      valor: valor || undefined,
      configurada: Boolean(valor),
      sensivel: false,
      status: 'ATIVO',
    })),
  })
  listarServicos.mockResolvedValue([stone(), firebase()])
  consultarServico.mockImplementation(async (servico) =>
    servico === codigo ? firebase() : stone(),
  )
  atualizarServico.mockImplementation(async (_, alterados) => {
    Object.assign(valores, alterados)
    return firebase()
  })

  const pagina = mount(SistemaPagina)
  await flushPromises()
  const form = pagina.get('form[aria-labelledby=servico-firebase-android]')
  const idDev = '#servico-firebase-android-dev-projectid'
  const idProd = '#servico-firebase-android-prod-projectid'
  const toggleProd = '#servico-firebase-android-prod-enabled'
  expect(form.text()).toContain('Firebase Cloud Messaging (Android)')
  expect(form.get<HTMLInputElement>(idDev).element.value).toBe('hub-servicos-99932')
  expect(form.get<HTMLSelectElement>(toggleProd).element.value).toBe('false')
  await form.get(idProd).setValue('hub-prod-teste')
  await form.get(toggleProd).setValue('true')
  await form.trigger('submit')
  await flushPromises()

  expect(atualizarServico).toHaveBeenCalledExactlyOnceWith(codigo, {
    [projetoProd]: 'hub-prod-teste',
    [envioProd]: 'true',
  })
  expect(form.get<HTMLInputElement>(idProd).element.value).toBe('hub-prod-teste')
  expect(form.get<HTMLSelectElement>(toggleProd).element.value).toBe('true')
  expect(form.get<HTMLInputElement>(idDev).element.value).toBe('hub-servicos-99932')
  pagina.unmount()
})

it('edita um único DEV_MODE global e separa as sete configurações Stone por ambiente', async () => {
  const identificadores = [
    'stone.dev.accountId',
    'stone.dev.publicKey',
    'stone.dev.secretKey',
    'stone.dev.recipientMaster',
    'stone.prod.accountId',
    'stone.prod.publicKey',
    'stone.prod.recipientMaster',
  ]
  consultarServico.mockResolvedValue({
    servico: 'STONE',
    configuracoes: identificadores.map((chave) => ({
      chave,
      sensivel: chave.endsWith('secretKey'),
      configurada: false,
      status: 'ATIVO',
    })),
  })
  const pagina = mount(SistemaPagina)
  await flushPromises()
  const ambiente = pagina.get('[aria-labelledby=titulo-ambiente]')
  expect(pagina.findAll('[role=switch]')).toHaveLength(2)
  const toggle = ambiente.get<HTMLInputElement>('[role=switch]')
  expect(toggle.element.checked).toBe(true)
  expect(ambiente.text()).toContain('Ativado')
  await toggle.setValue(false)
  expect(ambiente.text()).toContain('Desativado')
  await flushPromises()
  expect(alterarDevMode).toHaveBeenCalledExactlyOnceWith(false)
  expect(pagina.get('[aria-labelledby=titulo-ambiente]').text()).toContain('Produção (PROD)')
  const card = pagina.get('[aria-labelledby=servico-stone]')
  expect(card.findAll('input[type=text]')).toHaveLength(7)
  expect(card.find('#servico-stone-prod-secretkey').exists()).toBe(false)
  expect(card.text()).toContain('A chave secreta de produção ficará disponível')
  expect(card.findAll('h4').map((titulo) => titulo.text())).toEqual([
    'Desenvolvimento (DEV)',
    'Produção (PROD)',
    'Conta de recebimentos da plataforma',
  ])
  pagina.unmount()
})

it('mostra o tipo de telefone antes do número nas três modalidades do formulário Stone', async () => {
  const pagina = mount(SistemaPagina)
  await flushPromises()
  const card = pagina.get('[aria-labelledby=servico-stone]')
  const cadastrar = card.findAll('button').find((botao) => botao.text().includes('Cadastrar conta'))
  expect(cadastrar).toBeDefined()
  await cadastrar!.trigger('click')
  await flushPromises()

  function esperarSelectAntesDoTelefone(idSelect: string, idTelefone: string) {
    const seletor = pagina.get(`#${idSelect}`).element
    const telefone = pagina.get(`#${idTelefone}`).element
    expect(
      seletor.compareDocumentPosition(telefone) & Node.DOCUMENT_POSITION_FOLLOWING,
    ).toBeTruthy()
  }

  esperarSelectAntesDoTelefone('plataforma-pf-tipo-telefone', 'plataforma-pf-telefone')
  await pagina.get('#plataforma-modalidade').setValue('CORPORATION')
  await flushPromises()
  esperarSelectAntesDoTelefone('plataforma-empresa-tipo-telefone', 'plataforma-empresa-telefone')
  esperarSelectAntesDoTelefone(
    'plataforma-representante-tipo-telefone',
    'plataforma-representante-telefone',
  )
  pagina.unmount()
})

it('carrega o toggle desligado e edita a chave PROD quando ela faz parte do catálogo da API', async () => {
  consultarDevMode.mockResolvedValue({ devMode: false })
  alterarDevMode.mockResolvedValue({ devMode: true })
  let valor = 'credencial-producao-de-teste'
  consultarServico.mockImplementation(async () => ({
    servico: 'STONE',
    configuracoes: [
      ...stone().configuracoes,
      {
        chave: 'stone.prod.secretKey',
        sensivel: true,
        configurada: true,
        valor,
        status: 'ATIVO',
      },
    ],
  }))
  atualizarServico.mockImplementation(async (_, valores) => {
    valor = valores['stone.prod.secretKey']
  })
  const pagina = mount(SistemaPagina)
  await flushPromises()
  const ambiente = pagina.get('[aria-labelledby=titulo-ambiente]')
  const toggle = ambiente.get<HTMLInputElement>('[role=switch]')
  expect(toggle.element.checked).toBe(false)
  expect(ambiente.text()).toContain('Desativado')
  await toggle.setValue(true)
  await flushPromises()
  expect(alterarDevMode).toHaveBeenCalledExactlyOnceWith(true)

  const formulario = pagina.get('form[aria-labelledby=servico-stone]')
  const campo = formulario.get<HTMLInputElement>('#servico-stone-prod-secretkey')
  expect(campo.element.type).toBe('text')
  expect(campo.element.value).toBe(valor)
  campo.element.select()
  expect(
    campo.element.value.slice(campo.element.selectionStart!, campo.element.selectionEnd!),
  ).toBe(valor)
  await campo.setValue('credencial-producao-atualizada')
  await formulario.trigger('submit')
  await flushPromises()
  expect(atualizarServico).toHaveBeenCalledExactlyOnceWith('STONE', {
    'stone.prod.secretKey': 'credencial-producao-atualizada',
  })
  expect(formulario.get<HTMLInputElement>('#servico-stone-prod-secretkey').element.value).toBe(
    valor,
  )
  expect(formulario.text()).not.toContain('A chave secreta de produção ficará disponível')
  pagina.unmount()
})

it('mostra as chaves DEV e PROD juntas e omite a chave apagada ao salvar outros campos', async () => {
  const resposta = {
    servico: 'STONE',
    configuracoes: [
      ...stone('chave-dev-de-teste').configuracoes,
      {
        chave: 'stone.prod.secretKey',
        sensivel: true,
        configurada: true,
        valor: 'chave-prod-de-teste',
        status: 'ATIVO',
      },
      {
        chave: 'stone.prod.accountId',
        sensivel: false,
        configurada: true,
        valor: 'conta-atual',
        status: 'ATIVO',
      },
    ],
  }
  consultarServico.mockResolvedValue(resposta)
  atualizarServico.mockResolvedValue(undefined)
  const gravacao = vi.spyOn(Storage.prototype, 'setItem')
  const pagina = mount(SistemaPagina)
  try {
    await flushPromises()
    const formulario = pagina.get('form[aria-labelledby=servico-stone]')
    for (const [id, valor] of [
      ['#servico-stone-dev-secretkey', 'chave-dev-de-teste'],
      ['#servico-stone-prod-secretkey', 'chave-prod-de-teste'],
    ]) {
      const campo = formulario.get<HTMLInputElement>(id).element
      expect(campo.type).toBe('text')
      campo.select()
      expect(campo.value.slice(campo.selectionStart!, campo.selectionEnd!)).toBe(valor)
    }
    await formulario.get('#servico-stone-dev-secretkey').setValue(' ')
    await formulario.get('#servico-stone-prod-accountid').setValue('nova-conta')
    await formulario.trigger('submit')
    await flushPromises()
    expect(atualizarServico).toHaveBeenCalledExactlyOnceWith('STONE', {
      'stone.prod.accountId': 'nova-conta',
    })
    expect(formulario.get<HTMLInputElement>('#servico-stone-dev-secretkey').element.value).toBe(
      'chave-dev-de-teste',
    )
    expect(gravacao).not.toHaveBeenCalled()
  } finally {
    gravacao.mockRestore()
    pagina.unmount()
  }
})

it('restaura o estado salvo quando o backend rejeita a alteração do toggle', async () => {
  alterarDevMode.mockRejectedValue(new ErroApi('Indisponível', 503))
  const pagina = mount(SistemaPagina)
  await flushPromises()
  const ambiente = pagina.get('[aria-labelledby=titulo-ambiente]')
  const toggle = ambiente.get<HTMLInputElement>('[role=switch]')
  await toggle.setValue(false)
  await flushPromises()
  expect(alterarDevMode).toHaveBeenCalledExactlyOnceWith(false)
  expect(toggle.element.checked).toBe(true)
  expect(ambiente.text()).toContain('Desenvolvimento (DEV)')
  expect(ambiente.get('[role=alert]').text()).toContain('Não foi possível atualizar')
  pagina.unmount()
})

it('ativa o monitor de serviços persistido e restaura o toggle em caso de erro', async () => {
  const pagina = mount(SistemaPagina)
  await flushPromises()
  const monitor = pagina.get('[aria-labelledby=titulo-monitor-servicos]')
  expect(monitor.text()).toContain('Monitor de serviços contratados')
  expect(monitor.text()).toContain('Desativado')
  const toggle = monitor.get<HTMLInputElement>('[role=switch]')
  expect(toggle.element.checked).toBe(false)
  await toggle.setValue(true)
  await flushPromises()
  expect(alterarMonitorServicos).toHaveBeenCalledExactlyOnceWith(true)
  expect(toggle.element.checked).toBe(true)
  expect(monitor.text()).toContain('Ativado')
  pagina.unmount()

  alterarMonitorServicos.mockRejectedValueOnce(new ErroApi('Indisponível', 503))
  consultarMonitorServicos.mockResolvedValueOnce({ ativo: true })
  const paginaComErro = mount(SistemaPagina)
  await flushPromises()
  const monitorComErro = paginaComErro.get('[aria-labelledby=titulo-monitor-servicos]')
  const toggleComErro = monitorComErro.get<HTMLInputElement>('[role=switch]')
  expect(toggleComErro.element.checked).toBe(true)
  await toggleComErro.setValue(false)
  await flushPromises()
  expect(toggleComErro.element.checked).toBe(true)
  expect(monitorComErro.get('[role=alert]').text()).toContain('Não foi possível atualizar')
  paginaComErro.unmount()
})

describe('credenciais dos serviços', () => {
  it('exibe a chave integral e selecionável sem escrever em storage ou console', async () => {
    const chaveStone = 'stone-ficticia-completa+-'
    const gravar = vi.spyOn(Storage.prototype, 'setItem')
    const logs = ['log', 'info', 'debug', 'warn', 'error'].map((metodo) =>
      vi.spyOn(console, metodo as 'log'),
    )
    consultarServico.mockResolvedValue(stone(chaveStone))
    const pagina = mount(SistemaPagina)
    try {
      await flushPromises()
      expect(consultarServico.mock.calls).toEqual([['STONE']])
      for (const [seletor, chave] of [['#servico-stone-dev-secretkey', chaveStone]]) {
        const campo = pagina.get<HTMLInputElement>(seletor).element
        expect(campo.type).toBe('text')
        expect(campo.value).toBe(chave)
        campo.select()
        expect(campo.value.slice(campo.selectionStart!, campo.selectionEnd!)).toBe(chave)
      }
      expect(gravar).not.toHaveBeenCalled()
      for (const log of logs)
        expect(JSON.stringify(log.mock.calls)).not.toContain('ficticia-completa')
    } finally {
      pagina.unmount()
      gravar.mockRestore()
      for (const log of logs) log.mockRestore()
    }
  })

  it.each([['STONE', 'stone.dev.secretKey', '#servico-stone-dev-secretkey']] as const)(
    'cadastra, substitui e recupera a chave de %s ao reabrir',
    async (codigo, campo, seletor) => {
      let salva: string | undefined
      consultarServico.mockImplementation(() => Promise.resolve(stone(salva)))
      atualizarServico.mockImplementation((_, valores) => {
        salva = valores[campo]
        return Promise.resolve(stone())
      })
      const pagina = mount(SistemaPagina)
      await flushPromises()
      const formulario = pagina.get(`form[aria-labelledby=servico-${codigo.toLowerCase()}]`)
      expect(formulario.get<HTMLInputElement>(seletor).element.value).toBe('')
      for (const chave of ['teste-ficticia-inicial', 'teste-ficticia-nova']) {
        await formulario.get(seletor).setValue(chave)
        await formulario.trigger('submit')
        await flushPromises()
        expect(atualizarServico).toHaveBeenLastCalledWith(codigo, { [campo]: chave })
        expect(formulario.get<HTMLInputElement>(seletor).element.value).toBe(chave)
        expect(formulario.text()).toContain('Credencial configurada')
      }
      pagina.unmount()
      const reaberta = mount(SistemaPagina)
      await flushPromises()
      expect(reaberta.get<HTMLInputElement>(seletor).element.value).toBe('teste-ficticia-nova')
      reaberta.unmount()
    },
  )

  it('mostra erro seguro se o servidor recusar uma alteração', async () => {
    atualizarServico.mockRejectedValue(new ErroApi('não exibir conteúdo sensível', 503))
    const pagina = mount(SistemaPagina)
    await flushPromises()
    const formulario = pagina.get('form[aria-labelledby=servico-stone]')
    await formulario.get('#servico-stone-dev-secretkey').setValue('teste-ficticia')
    await formulario.trigger('submit')
    await flushPromises()
    expect(formulario.text()).toContain('Verifique a chave mestra configurada no backend')
    expect(formulario.text()).not.toContain('não exibir conteúdo sensível')
    pagina.unmount()
  })
})
