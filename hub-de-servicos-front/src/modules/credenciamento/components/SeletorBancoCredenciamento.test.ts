import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import SeletorBancoCredenciamento from './SeletorBancoCredenciamento.vue'

describe('seletor pesquisável de bancos', () => {
  it('filtra pelo código e envia apenas o código selecionado do catálogo Android', async () => {
    const wrapper = mount(SeletorBancoCredenciamento, {
      props: { id: 'banco', rotulo: 'Banco' },
    })
    const campo = wrapper.get('#banco')

    await campo.trigger('focus')
    await campo.setValue('001')

    const opcao = wrapper.get('[role="option"] button')
    expect(opcao.text()).toMatch(/^001 — /)
    await opcao.trigger('click')

    expect(wrapper.emitted('update:modelValue')?.at(-1)).toEqual(['001'])
    expect(wrapper.text()).toContain('Código enviado: 001')
  })
})
