<script setup lang="ts">
import { onBeforeUnmount, ref, watch } from 'vue'
import CampoTexto from '@/components/ui/CampoTexto.vue'
import { useConfiguracaoApi } from '@/modules/configuracao/services/configuracaoApi'
import { mascararCep } from '../mascarasCredenciamento'

export interface EnderecoFormulario {
  cep: string
  logradouro: string
  numero: string
  complemento: string
  bairro: string
  cidade: string
  uf: string
  pontoReferencia: string
}

interface Municipio {
  codigoIbge: number
  nome: string
  uf: string
}

interface RespostaViaCep {
  cep?: string
  logradouro?: string
  complemento?: string
  bairro?: string
  localidade?: string
  uf?: string
  ibge?: string
  erro?: boolean
}

const props = defineProps<{ idPrefixo: string; disabled?: boolean }>()
const endereco = defineModel<EnderecoFormulario>({ required: true })
const api = useConfiguracaoApi()
const estadoCep = ref('')
const estadoMunicipio = ref('')
const consultaCidade = ref(endereco.value.cidade)
const opcoesMunicipio = ref<Municipio[]>([])
const aberto = ref(false)
const buscandoMunicipio = ref(false)
let temporizadorBusca: ReturnType<typeof setTimeout> | undefined
let temporizadorFechamento: ReturnType<typeof setTimeout> | undefined
let geracaoMunicipio = 0
let geracaoCep = 0
let ultimoCep = ''

const ufs = new Set(
  'AC AL AP AM BA CE DF ES GO MA MT MS MG PA PB PR PE PI RJ RN RS RO RR SC SP SE TO'.split(' '),
)

function editar(chave: keyof EnderecoFormulario, valor: string) {
  endereco.value = { ...endereco.value, [chave]: valor }
}

watch(
  () => endereco.value.cidade,
  (cidade) => {
    if (!aberto.value) consultaCidade.value = cidade
  },
  { immediate: true },
)

watch(
  () => endereco.value.uf,
  (uf) => {
    const sigla = uf.trim().toUpperCase()
    const corrigida = /^[A-Z]{2}$/.test(sigla) && ufs.has(sigla) ? sigla : ''
    if (uf !== corrigida) editar('uf', corrigida)
  },
  { immediate: true },
)

function pesquisarMunicipios(termo: string) {
  clearTimeout(temporizadorBusca)
  const geracao = ++geracaoMunicipio
  estadoMunicipio.value = ''
  if (termo.trim().length < 2 || !aberto.value) {
    opcoesMunicipio.value = []
    buscandoMunicipio.value = false
    return
  }
  buscandoMunicipio.value = true
  temporizadorBusca = setTimeout(async () => {
    try {
      const encontrados = await api.consultarMunicipios(termo.trim())
      if (geracao !== geracaoMunicipio) return
      opcoesMunicipio.value = encontrados
      if (!encontrados.length) estadoMunicipio.value = 'Nenhum município encontrado.'
    } catch {
      if (geracao === geracaoMunicipio) {
        estadoMunicipio.value = 'Não foi possível consultar os municípios. Tente novamente.'
      }
    } finally {
      if (geracao === geracaoMunicipio) buscandoMunicipio.value = false
    }
  }, 180)
}

function focarCidade() {
  clearTimeout(temporizadorFechamento)
  aberto.value = true
  consultaCidade.value = endereco.value.cidade
  pesquisarMunicipios(consultaCidade.value)
}

function digitarCidade(valor: string) {
  consultaCidade.value = valor
  pesquisarMunicipios(valor)
}

function selecionarMunicipio(municipio: Municipio) {
  clearTimeout(temporizadorFechamento)
  endereco.value = { ...endereco.value, cidade: municipio.nome, uf: municipio.uf.toUpperCase() }
  consultaCidade.value = municipio.nome
  opcoesMunicipio.value = []
  aberto.value = false
  estadoMunicipio.value = ''
}

function fecharCidade() {
  clearTimeout(temporizadorFechamento)
  temporizadorFechamento = setTimeout(() => {
    aberto.value = false
    consultaCidade.value = endereco.value.cidade
    opcoesMunicipio.value = []
  }, 150)
}

function normalizarTexto(valor: string) {
  return valor
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .trim()
    .toLocaleLowerCase('pt-BR')
}

async function consultarCep() {
  const cep = endereco.value.cep.replace(/\D/g, '')
  if (!cep) return
  if (!/^[0-9]{8}$/.test(cep)) {
    estadoCep.value = 'Informe um CEP válido com oito dígitos.'
    return
  }
  if (cep === ultimoCep) return

  const geracao = ++geracaoCep
  const original = { ...endereco.value }
  estadoCep.value = 'Consultando ViaCEP…'
  try {
    const resposta = await fetch(`https://viacep.com.br/ws/${cep}/json/`, {
      headers: { Accept: 'application/json' },
      cache: 'no-store',
      signal: AbortSignal.timeout(10_000),
    })
    if (!resposta.ok) throw new Error('ViaCEP indisponível')
    const dados = (await resposta.json()) as RespostaViaCep
    if (geracao !== geracaoCep || endereco.value.cep.replace(/\D/g, '') !== cep) return
    if (dados.erro) {
      ultimoCep = cep
      estadoCep.value = 'CEP não encontrado.'
      return
    }
    if (dados.cep?.replace(/\D/g, '') !== cep) throw new Error('Resposta ViaCEP inválida')
    const uf = dados.uf?.toUpperCase() ?? ''
    const municipioValido =
      Boolean(dados.localidade?.trim()) &&
      Boolean(dados.ibge && /^[1-9][0-9]{6}$/.test(dados.ibge)) &&
      /^[A-Z]{2}$/.test(uf) &&
      ufs.has(uf)
    if (!municipioValido) throw new Error('Município inválido na resposta ViaCEP')

    const atualizacoes: Partial<EnderecoFormulario> = {}
    if (dados.logradouro?.trim() && endereco.value.logradouro === original.logradouro) {
      atualizacoes.logradouro = dados.logradouro.trim()
    }
    if (dados.bairro?.trim() && endereco.value.bairro === original.bairro) {
      atualizacoes.bairro = dados.bairro.trim()
    }
    if (
      dados.complemento?.trim() &&
      !endereco.value.complemento.trim() &&
      endereco.value.complemento === original.complemento
    ) {
      atualizacoes.complemento = dados.complemento.trim()
    }

    if (endereco.value.cidade === original.cidade && endereco.value.uf === original.uf) {
      let municipio = { nome: dados.localidade!.trim(), uf }
      try {
        const candidatos = await api.consultarMunicipios(dados.localidade!.trim())
        const correspondencia = candidatos.find(
          (item) =>
            normalizarTexto(item.nome) === normalizarTexto(dados.localidade!) && item.uf === uf,
        )
        if (correspondencia) municipio = { nome: correspondencia.nome, uf: correspondencia.uf }
      } catch {
        // ViaCEP fornece município e UF validados; a busca serve para canonicalizar o nome.
      }
      if (
        geracao === geracaoCep &&
        endereco.value.cidade === original.cidade &&
        endereco.value.uf === original.uf
      ) {
        atualizacoes.cidade = municipio.nome
        atualizacoes.uf = municipio.uf.toUpperCase()
      }
    }
    endereco.value = { ...endereco.value, ...atualizacoes }
    ultimoCep = cep
    estadoCep.value = 'Endereço consultado pelo ViaCEP.'
  } catch {
    if (geracao === geracaoCep)
      estadoCep.value = 'Não foi possível consultar o CEP. Tente novamente.'
  }
}

function tecladoCidade(evento: KeyboardEvent) {
  if (evento.key === 'Escape') fecharCidade()
  if (evento.key === 'Enter' && aberto.value && opcoesMunicipio.value.length === 1) {
    evento.preventDefault()
    selecionarMunicipio(opcoesMunicipio.value[0])
  }
}

onBeforeUnmount(() => {
  clearTimeout(temporizadorBusca)
  clearTimeout(temporizadorFechamento)
  geracaoMunicipio += 1
  geracaoCep += 1
})
</script>

<template>
  <div class="endereco-formulario">
    <CampoTexto
      :id="idPrefixo + '-cep'"
      :model-value="endereco.cep"
      rotulo="CEP"
      :formatar-entrada="mascararCep"
      entrada-numerica
      maxlength="9"
      autocomplete="postal-code"
      :disabled="disabled"
      @update:model-value="
        (valor) => {
          editar('cep', valor)
          if (valor.replace(/\D/g, '') !== ultimoCep) {
            ultimoCep = ''
            estadoCep = ''
          }
        }
      "
      @blur="consultarCep"
    />
    <p v-if="estadoCep" class="estado" role="status" aria-live="polite">{{ estadoCep }}</p>
    <div class="grade-endereco">
      <CampoTexto
        :id="idPrefixo + '-logradouro'"
        :model-value="endereco.logradouro"
        rotulo="Logradouro"
        maxlength="160"
        autocomplete="address-line1"
        :disabled="disabled"
        @update:model-value="(valor) => editar('logradouro', valor)"
      />
      <CampoTexto
        :id="idPrefixo + '-numero'"
        :model-value="endereco.numero"
        rotulo="Número"
        maxlength="20"
        autocomplete="address-line2"
        :disabled="disabled"
        @update:model-value="(valor) => editar('numero', valor)"
      />
      <CampoTexto
        :id="idPrefixo + '-complemento'"
        :model-value="endereco.complemento"
        rotulo="Complemento"
        maxlength="100"
        :disabled="disabled"
        @update:model-value="(valor) => editar('complemento', valor)"
      />
      <CampoTexto
        :id="idPrefixo + '-bairro'"
        :model-value="endereco.bairro"
        rotulo="Bairro"
        maxlength="100"
        autocomplete="address-line3"
        :disabled="disabled"
        @update:model-value="(valor) => editar('bairro', valor)"
      />
      <div class="cidade">
        <CampoTexto
          :id="idPrefixo + '-cidade'"
          :model-value="consultaCidade"
          rotulo="Cidade"
          maxlength="120"
          autocomplete="address-level2"
          placeholder="Pesquise e selecione a cidade"
          role="combobox"
          aria-autocomplete="list"
          :aria-expanded="aberto"
          :aria-controls="idPrefixo + '-municipios'"
          :disabled="disabled"
          @focus="focarCidade"
          @blur="fecharCidade"
          @keydown="tecladoCidade"
          @update:model-value="digitarCidade"
        />
        <ul v-if="aberto" :id="idPrefixo + '-municipios'" class="municipios" role="listbox">
          <li
            v-for="municipio in opcoesMunicipio"
            :key="municipio.codigoIbge"
            role="option"
            :aria-selected="false"
          >
            <button type="button" @mousedown.prevent @click="selecionarMunicipio(municipio)">
              {{ municipio.nome }} — {{ municipio.uf }}
            </button>
          </li>
          <li v-if="buscandoMunicipio" class="estado" role="option" aria-selected="false">
            Pesquisando municípios…
          </li>
          <li v-else-if="estadoMunicipio" class="estado" role="option" aria-selected="false">
            {{ estadoMunicipio }}
          </li>
        </ul>
      </div>
      <CampoTexto
        :id="idPrefixo + '-uf'"
        :model-value="endereco.uf"
        rotulo="UF"
        maxlength="2"
        autocomplete="address-level1"
        readonly
        :disabled="disabled"
        @update:model-value="(valor) => editar('uf', valor)"
      />
      <CampoTexto
        :id="idPrefixo + '-referencia'"
        :model-value="endereco.pontoReferencia"
        rotulo="Ponto de referência"
        maxlength="160"
        :disabled="disabled"
        @update:model-value="(valor) => editar('pontoReferencia', valor)"
      />
    </div>
    <p class="estado">
      O CEP busca o endereço no ViaCEP. Para corrigir a cidade, pesquise e selecione um município; a
      UF acompanha a seleção.
    </p>
  </div>
</template>

<style scoped>
.endereco-formulario,
.grade-endereco {
  display: grid;
  gap: var(--espaco-3);
}
.grade-endereco {
  grid-template-columns: repeat(auto-fit, minmax(12rem, 1fr));
}
.cidade {
  position: relative;
  min-width: 0;
}
.municipios {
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
.municipios button {
  width: 100%;
  border: 0;
  border-radius: var(--raio-sm);
  padding: var(--espaco-2) var(--espaco-3);
  background: transparent;
  color: var(--cor-texto);
  text-align: left;
  cursor: pointer;
}
.municipios button:hover,
.municipios button:focus-visible {
  background: var(--cor-primaria-suave);
}
.estado {
  color: var(--cor-texto-secundario);
  font-size: var(--fonte-xs);
}
.municipios .estado {
  padding: var(--espaco-3);
}
</style>
