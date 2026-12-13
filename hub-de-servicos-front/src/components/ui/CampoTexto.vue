<script setup lang="ts">
import { nextTick, ref, watch } from 'vue'

defineOptions({ inheritAttrs: false })
const props = defineProps<{
  id: string
  rotulo: string
  tipo?: 'text' | 'email' | 'password' | 'date' | 'tel'
  erro?: string
  descricao?: string
  autocomplete?: string
  formatarEntrada?: (valor: string) => string
  entradaNumerica?: boolean
  cursorAlfanumerico?: boolean
  limparAoApagarUltimo?: boolean
}>()
const valor = defineModel<string>({ default: '' })
const entrada = ref<HTMLInputElement>()
defineExpose({ focar: () => entrada.value?.focus() })

watch(
  () => [valor.value, props.formatarEntrada] as const,
  ([atual, formatarEntrada]) => {
    if (!formatarEntrada) return
    const formatado = formatarEntrada(atual)
    if (formatado !== atual) valor.value = formatado
  },
  { immediate: true },
)

function atualizar(evento: Event) {
  const input = evento.currentTarget as HTMLInputElement
  const bruto = input.value
  const anterior = valor.value
  const cursor = input.selectionStart ?? bruto.length
  const textoAntesDoCursor = bruto.slice(0, cursor)
  const digitosAntes = textoAntesDoCursor.replace(
    props.cursorAlfanumerico ? /[^0-9A-Z]/gi : /\D/g,
    '',
  ).length
  let formatado = props.formatarEntrada ? props.formatarEntrada(bruto) : bruto

  if (
    props.limparAoApagarUltimo &&
    'inputType' in evento &&
    typeof evento.inputType === 'string' &&
    evento.inputType.startsWith('delete') &&
    bruto.length < anterior.length
  ) {
    const centavosAntes = Number(anterior.replace(/\D/g, '').slice(0, 12) || 0)
    if (centavosAntes <= 1) formatado = ''
  }

  valor.value = formatado
  input.value = formatado
  if (props.formatarEntrada) {
    const posicao = posicionarCursor(
      formatado,
      digitosAntes,
      cursor >= bruto.length,
      props.cursorAlfanumerico ?? false,
    )
    void nextTick(() => input.setSelectionRange(posicao, posicao))
  }
}

function posicionarCursor(
  texto: string,
  quantidade: number,
  noFim: boolean,
  aceitarLetras: boolean,
) {
  if (noFim) return texto.length
  const caractereValido = aceitarLetras ? /[0-9A-Z]/i : /[0-9]/
  if (quantidade <= 0) {
    const primeiraParte = texto.search(caractereValido)
    return primeiraParte < 0 ? 0 : primeiraParte
  }
  let encontrados = 0
  for (let indice = 0; indice < texto.length; indice += 1) {
    if (caractereValido.test(texto[indice]) && ++encontrados === quantidade) return indice + 1
  }
  return texto.length
}
</script>

<template>
  <div class="campo" :class="{ 'campo--erro': erro }">
    <label :for="id" class="campo__rotulo">{{ rotulo }}</label>
    <div class="campo__controle">
      <input
        :id="id"
        ref="entrada"
        :value="valor"
        @input="atualizar"
        v-bind="$attrs"
        :type="tipo || 'text'"
        :inputmode="entradaNumerica ? 'numeric' : undefined"
        :autocomplete="autocomplete"
        :aria-invalid="!!erro"
        :aria-describedby="[descricao, erro && id + '-erro'].filter(Boolean).join(' ') || undefined"
      />
      <div v-if="$slots.acao" class="campo__acao"><slot name="acao" /></div>
    </div>
    <p v-if="erro" :id="id + '-erro'" class="campo__erro">{{ erro }}</p>
  </div>
</template>

<style scoped>
.campo {
  display: grid;
  gap: var(--espaco-2);
}
.campo__rotulo {
  font-size: var(--fonte-sm);
  font-weight: var(--peso-forte);
}
.campo__controle {
  display: flex;
  align-items: center;
  min-height: var(--altura-controle);
  background: var(--cor-superficie);
  border: var(--borda-fina) solid var(--cor-borda);
  border-radius: var(--raio-sm);
  transition:
    border-color var(--transicao-rapida),
    box-shadow var(--transicao-rapida);
}
.campo__controle:hover {
  border-color: var(--cor-borda-hover);
}
.campo__controle:focus-within {
  border-color: var(--cor-primaria-texto);
  box-shadow: 0 0 0 3px var(--cor-primaria-suave);
}
.campo input {
  width: 100%;
  min-width: 0;
  border: 0;
  outline: none;
  background: transparent;
  color: var(--cor-texto);
  padding: var(--espaco-4);
  font-size: var(--fonte-md);
}
.campo input::placeholder {
  color: var(--cor-texto-secundario);
}
.campo input:disabled {
  opacity: 0.65;
}
.campo__acao {
  padding-right: var(--espaco-2);
  display: flex;
}
.campo--erro .campo__controle {
  border-color: var(--cor-erro);
}
.campo__erro {
  color: var(--cor-erro);
  font-size: var(--fonte-xs);
  line-height: 1.5;
}
</style>
