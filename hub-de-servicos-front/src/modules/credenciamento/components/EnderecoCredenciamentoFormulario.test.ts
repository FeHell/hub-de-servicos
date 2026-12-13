import { defineComponent, nextTick, ref } from 'vue'
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import EnderecoCredenciamentoFormulario from './EnderecoCredenciamentoFormulario.vue'

const consultarMunicipiosMock = vi.hoisted(() => vi.fn())
vi.mock('@/modules/configuracao/services/configuracaoApi', () => ({
  useConfiguracaoApi: () => ({ consultarMunicipios: consultarMunicipiosMock }),
}))

const enderecoVazio = () => ({
  cep: '',
  logradouro: '',
  numero: '',
  complemento: '',
  bairro: '',
  cidade: '',
  uf: '',
  pontoReferencia: '',
})

const HospedeiroEndereco = defineComponent({
  components: { EnderecoCredenciamentoFormulario },
  setup() {
    return { endereco: ref(enderecoVazio()) }
  },
  template: '<EnderecoCredenciamentoFormulario v-model="endereco" id-prefixo="teste" />',
})

describe('endereço de credenciamento', () => {
  beforeEach(() => {
    consultarMunicipiosMock.mockReset()
  })
  afterEach(() => vi.unstubAllGlobals())

  it('consulta ViaCEP, preenche somente dados ainda não editados e sincroniza cidade/UF', async () => {
    consultarMunicipiosMock.mockResolvedValue([
      { codigoIbge: 3170206, nome: 'Uberlândia', uf: 'MG' },
    ])
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue({
        ok: true,
        json: async () => ({
          cep: '38408-000',
          logradouro: 'Rua Teste',
          complemento: 'Centro',
          bairro: 'Brasil',
          localidade: 'Uberlandia',
          uf: 'mg',
          ibge: '3170206',
        }),
      }),
    )
    const wrapper = mount(HospedeiroEndereco)

    await wrapper.get('#teste-cep').setValue('38408000')
    expect((wrapper.get('#teste-cep').element as HTMLInputElement).value).toBe('38408-000')
    await wrapper.get('#teste-cep').trigger('blur')
    await flushPromises()
    await nextTick()

    const endereco = wrapper.findComponent(EnderecoCredenciamentoFormulario).props('modelValue')
    expect(endereco).toMatchObject({
      logradouro: 'Rua Teste',
      bairro: 'Brasil',
      cidade: 'Uberlândia',
      uf: 'MG',
    })
  })

  it('permite pesquisar e selecionar município, definindo a UF correspondente', async () => {
    consultarMunicipiosMock.mockResolvedValue([
      { codigoIbge: 3550308, nome: 'São Paulo', uf: 'SP' },
    ])
    const wrapper = mount(HospedeiroEndereco)
    const cidade = wrapper.get('#teste-cidade')

    await cidade.trigger('focus')
    await cidade.setValue('Sao Paulo')
    await new Promise((resolver) => setTimeout(resolver, 220))
    await flushPromises()

    expect(wrapper.text()).toContain('São Paulo — SP')
    await wrapper.get('[role="option"] button').trigger('click')
    await nextTick()

    const endereco = wrapper.findComponent(EnderecoCredenciamentoFormulario).props('modelValue')
    expect(endereco).toMatchObject({ cidade: 'São Paulo', uf: 'SP' })
  })
})
