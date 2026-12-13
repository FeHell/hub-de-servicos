import { defineComponent, ref } from 'vue'
import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import CampoTexto from './CampoTexto.vue'
import { mascararEntrada } from '@/modules/credenciamento/mascarasCredenciamento'

const Hospedeiro = defineComponent({
  components: { CampoTexto },
  setup() {
    return {
      cpf: ref(''),
      documento: ref(''),
      telefone: ref(''),
      cep: ref(''),
      moeda: ref(''),
      cpfFormatado: (valor: string) => mascararEntrada(valor, 'cpf'),
      documentoFormatado: (valor: string) => mascararEntrada(valor, 'documento'),
      telefoneFormatado: (valor: string) => mascararEntrada(valor, 'telefone'),
      cepFormatado: (valor: string) => mascararEntrada(valor, 'cep'),
      moedaFormatada: (valor: string) => mascararEntrada(valor, 'moeda'),
    }
  },
  template: `
    <CampoTexto id="cpf" v-model="cpf" rotulo="CPF" :formatar-entrada="cpfFormatado" entrada-numerica />
    <CampoTexto id="documento" v-model="documento" rotulo="Documento" :formatar-entrada="documentoFormatado" cursor-alfanumerico />
    <CampoTexto id="telefone" v-model="telefone" rotulo="Telefone" :formatar-entrada="telefoneFormatado" entrada-numerica />
    <CampoTexto id="cep" v-model="cep" rotulo="CEP" :formatar-entrada="cepFormatado" entrada-numerica />
    <CampoTexto id="moeda" v-model="moeda" rotulo="Renda" :formatar-entrada="moedaFormatada" entrada-numerica limpar-ao-apagar-ultimo />
  `,
})

describe('CampoTexto formatado', () => {
  it('aplica máscara ao digitar e ao colar nos inputs efetivamente renderizados', async () => {
    const wrapper = mount(Hospedeiro)
    await wrapper.get('#cpf').setValue('12345678900')
    await wrapper.get('#documento').setValue('12345678000190')
    await wrapper.get('#telefone').setValue('34999998888')
    await wrapper.get('#cep').setValue('38408000')
    await wrapper.get('#moeda').setValue('123456')

    expect((wrapper.get('#cpf').element as HTMLInputElement).value).toBe('123.456.789-00')
    expect((wrapper.get('#documento').element as HTMLInputElement).value).toBe('12.345.678/0001-90')
    expect((wrapper.get('#telefone').element as HTMLInputElement).value).toBe('(34) 99999-8888')
    expect((wrapper.get('#cep').element as HTMLInputElement).value).toBe('38408-000')
    expect((wrapper.get('#moeda').element as HTMLInputElement).value).toContain('1.234,56')
  })

  it('retorna o documento dinâmico de CNPJ para CPF quando os dígitos são apagados', async () => {
    const wrapper = mount(Hospedeiro)
    const documento = wrapper.get('#documento')

    await documento.setValue('12345678000190')
    expect((documento.element as HTMLInputElement).value).toBe('12.345.678/0001-90')
    await documento.setValue('12345678900')
    expect((documento.element as HTMLInputElement).value).toBe('123.456.789-00')
  })
})
