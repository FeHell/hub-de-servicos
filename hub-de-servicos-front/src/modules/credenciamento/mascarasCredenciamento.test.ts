import { describe, expect, it } from 'vitest'
import {
  documentoParaBackend,
  dinheiroParaBackend,
  mascararDocumento,
  mascararEntrada,
  mascararTelefone,
  telefoneParaBackend,
} from './mascarasCredenciamento'

describe('máscaras do formulário de credenciamento', () => {
  it('formata CPF e alterna o documento dinâmico entre CPF e CNPJ', () => {
    expect(mascararDocumento('12345678900', 'cpf')).toBe('123.456.789-00')
    expect(mascararDocumento('12345678900', 'documento')).toBe('123.456.789-00')
    expect(mascararDocumento('12345678000190', 'documento')).toBe('12.345.678/0001-90')
    expect(mascararDocumento('12.345.678/0001-90', 'documento')).toBe('12.345.678/0001-90')
    expect(mascararDocumento('12345678900', 'documento')).toBe('123.456.789-00')
    expect(documentoParaBackend('12.345.678/0001-90')).toBe('12345678000190')
  })

  it('formata CNPJ e permite os caracteres alfanuméricos do contrato atual', () => {
    expect(mascararDocumento('12345678000190', 'cnpj')).toBe('12.345.678/0001-90')
    expect(mascararDocumento('12ABC3450001DE', 'cnpj')).toBe('12.ABC.345/0001-DE')
  })

  it('formata telefone móvel/fixo e envia o telefone no padrão +55', () => {
    expect(mascararTelefone('34999998888')).toBe('(34) 99999-8888')
    expect(mascararTelefone('3433334444')).toBe('(34) 3333-4444')
    expect(mascararTelefone('+5534999998888')).toBe('(34) 99999-8888')
    expect(telefoneParaBackend('(34) 99999-8888')).toBe('+5534999998888')
  })

  it('formata CEP e moeda e serializa valores decimais para o backend', () => {
    expect(mascararEntrada('38408000', 'cep')).toBe('38408-000')
    expect(mascararEntrada('123456', 'moeda')).toContain('1.234,56')
    expect(dinheiroParaBackend('R$ 1.234,56')).toBe('1234.56')
    expect(dinheiroParaBackend('')).toBeNull()
  })
})
