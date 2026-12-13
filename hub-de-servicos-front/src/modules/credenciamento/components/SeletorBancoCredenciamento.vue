<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import catalogoTexto from '../dados/catalogo_bancos.tsv?raw'

interface Banco {
  codigo: string
  nome: string
  nomeReduzido: string
  busca: string
}

const props = defineProps<{ id: string; rotulo: string; disabled?: boolean }>()
const codigo = defineModel<string>({ default: '' })
const aberto = ref(false)
const consulta = ref('')
const botaoFechar = ref<ReturnType<typeof setTimeout>>()

function normalizarBusca(texto: string) {
  return texto
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLocaleLowerCase('pt-BR')
    .replace(/[^a-z0-9]+/g, ' ')
    .trim()
}

const bancos: Banco[] = catalogoTexto
  .trimEnd()
  .split('\n')
  .map((linha) => {
    const [codigoBanco, nome = '', nomeReduzido = ''] = linha.split('\t')
    return {
      codigo: codigoBanco,
      nome,
      nomeReduzido,
      busca: normalizarBusca(`${codigoBanco} ${nome} ${nomeReduzido}`),
    }
  })

const selecionado = computed(() => bancos.find((banco) => banco.codigo === codigo.value))
const rotuloSelecionado = (banco: Banco) => `${banco.codigo} — ${banco.nome}`

watch(
  codigo,
  (atual) => {
    if (!atual) {
      if (!aberto.value) consulta.value = ''
      return
    }
    const banco = bancos.find((item) => item.codigo === atual)
    consulta.value = banco ? rotuloSelecionado(banco) : atual
  },
  { immediate: true },
)

const opcoes = computed(() => {
  const termo = normalizarBusca(consulta.value)
  if (/^[0-9]{3}$/.test(termo)) {
    return bancos.filter((banco) => banco.codigo === termo)
  }
  const partes = termo.split(' ').filter(Boolean)
  return bancos.filter((banco) => partes.every((parte) => banco.busca.includes(parte))).slice(0, 25)
})

function pesquisar(evento: Event) {
  const input = evento.currentTarget as HTMLInputElement
  consulta.value = input.value
  aberto.value = true
  if (selecionado.value && consulta.value !== rotuloSelecionado(selecionado.value)) {
    codigo.value = ''
  }
}

function abrir() {
  if (props.disabled) return
  clearTimeout(botaoFechar.value)
  aberto.value = true
  if (selecionado.value) consulta.value = rotuloSelecionado(selecionado.value)
}

function fecharDepoisDoFoco() {
  clearTimeout(botaoFechar.value)
  botaoFechar.value = setTimeout(() => {
    aberto.value = false
    if (selecionado.value) consulta.value = rotuloSelecionado(selecionado.value)
  }, 150)
}

function escolher(banco: Banco) {
  clearTimeout(botaoFechar.value)
  codigo.value = banco.codigo
  consulta.value = rotuloSelecionado(banco)
  aberto.value = false
}

function teclado(evento: KeyboardEvent) {
  if (evento.key === 'Escape') {
    aberto.value = false
    if (selecionado.value) consulta.value = rotuloSelecionado(selecionado.value)
  } else if (evento.key === 'Enter' && aberto.value && opcoes.value.length === 1) {
    evento.preventDefault()
    escolher(opcoes.value[0])
  }
}

onBeforeUnmount(() => clearTimeout(botaoFechar.value))
</script>

<template>
  <div class="seletor-banco">
    <label :for="id">{{ rotulo }}</label>
    <div class="controle">
      <input
        :id="id"
        :value="consulta"
        :disabled="disabled"
        role="combobox"
        aria-autocomplete="list"
        :aria-expanded="aberto"
        :aria-controls="id + '-opcoes'"
        autocomplete="off"
        placeholder="Pesquise pelo código ou nome do banco"
        @focus="abrir"
        @blur="fecharDepoisDoFoco"
        @input="pesquisar"
        @keydown="teclado"
      />
      <ul v-if="aberto" :id="id + '-opcoes'" class="opcoes" role="listbox">
        <li
          v-for="banco in opcoes"
          :key="banco.codigo"
          role="option"
          :aria-selected="codigo === banco.codigo"
        >
          <button type="button" @mousedown.prevent @click="escolher(banco)">
            <strong>{{ banco.codigo }}</strong> — {{ banco.nome }}
          </button>
        </li>
        <li
          v-if="consulta.trim() && opcoes.length === 0"
          class="vazio"
          role="option"
          aria-selected="false"
        >
          Nenhum banco encontrado. Selecione um item do catálogo.
        </li>
      </ul>
    </div>
    <small v-if="codigo && selecionado" class="ajuda">Código enviado: {{ codigo }}</small>
    <small v-else class="ajuda"
      >Escolha um banco da lista; o código de três dígitos será enviado.</small
    >
  </div>
</template>

<style scoped>
.seletor-banco {
  display: grid;
  gap: var(--espaco-2);
  min-width: 0;
}
.controle {
  position: relative;
  min-width: 0;
}
label {
  font-size: var(--fonte-sm);
  font-weight: var(--peso-forte);
}
input {
  width: 100%;
  min-height: var(--altura-controle);
  border: var(--borda-fina) solid var(--cor-borda);
  border-radius: var(--raio-sm);
  background: var(--cor-superficie);
  color: var(--cor-texto);
  padding: var(--espaco-3) var(--espaco-4);
  font-size: var(--fonte-md);
}
input:focus {
  outline: 2px solid var(--cor-primaria-texto);
  outline-offset: 1px;
}
.opcoes {
  position: absolute;
  z-index: 2;
  top: 100%;
  right: 0;
  left: 0;
  max-height: 17rem;
  overflow: auto;
  margin: var(--espaco-1) 0 0;
  padding: var(--espaco-1);
  list-style: none;
  border: var(--borda-fina) solid var(--cor-borda);
  border-radius: var(--raio-sm);
  background: var(--cor-superficie);
  box-shadow: var(--sombra-media);
}
.opcoes button {
  width: 100%;
  border: 0;
  border-radius: var(--raio-sm);
  padding: var(--espaco-2) var(--espaco-3);
  background: transparent;
  color: var(--cor-texto);
  text-align: left;
  cursor: pointer;
}
.opcoes button:hover,
.opcoes button:focus-visible {
  background: var(--cor-primaria-suave);
}
.vazio,
.ajuda {
  color: var(--cor-texto-secundario);
  font-size: var(--fonte-xs);
}
.vazio {
  padding: var(--espaco-3);
}
</style>
