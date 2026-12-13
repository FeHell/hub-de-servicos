<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import BotaoBase from '@/components/ui/BotaoBase.vue'
import CampoTexto from '@/components/ui/CampoTexto.vue'
import { dinheiroParaBackend, mascararEntrada } from '@/modules/credenciamento/mascarasCredenciamento'
import { useConfiguracaoApi, type ParametrosAnuncio } from '../services/configuracaoApi'

interface FormularioParametrosAnuncio {
  precoPushPorData: string
  precoBannerPorPeriodo: string
  horasPorPeriodoBanner: number
  maximoPeriodosBanner: number
}

const api = useConfiguracaoApi()
const atual = ref<FormularioParametrosAnuncio>()
const formulario = ref<FormularioParametrosAnuncio>()
const carregando = ref(false)
const salvando = ref(false)
const erro = ref('')
const aviso = ref('')
const alterado = computed(() => JSON.stringify(atual.value) !== JSON.stringify(formulario.value))
const precosValidos = computed(() => {
  const valores = formulario.value
  return !!valores && dinheiroParaBackend(valores.precoPushPorData) !== null &&
    dinheiroParaBackend(valores.precoBannerPorPeriodo) !== null
})

function exibirPreco(valor: number) {
  return mascararEntrada(String(Math.round(valor * 100)), 'moeda')
}

function comoFormulario(dados: ParametrosAnuncio): FormularioParametrosAnuncio {
  return {
    precoPushPorData: exibirPreco(dados.precoPushPorData),
    precoBannerPorPeriodo: exibirPreco(dados.precoBannerPorPeriodo),
    horasPorPeriodoBanner: dados.horasPorPeriodoBanner,
    maximoPeriodosBanner: dados.maximoPeriodosBanner,
  }
}

function limitarPreco(valor: string) {
  return mascararEntrada(valor.replace(/\D/g, '').slice(0, 10), 'moeda')
}

onMounted(carregar)

async function carregar() {
  carregando.value = true
  erro.value = ''
  try {
    const dados = await api.consultarParametrosAnuncio()
    atual.value = comoFormulario(dados)
    formulario.value = comoFormulario(dados)
  } catch {
    erro.value = 'Não foi possível carregar os valores de divulgação.'
  } finally {
    carregando.value = false
  }
}

async function salvar() {
  if (salvando.value || !formulario.value || !alterado.value || !precosValidos.value) return
  salvando.value = true
  erro.value = ''
  aviso.value = ''
  try {
    const dados = await api.atualizarParametrosAnuncio({
      precoPushPorData: Number(dinheiroParaBackend(formulario.value.precoPushPorData)),
      precoBannerPorPeriodo: Number(dinheiroParaBackend(formulario.value.precoBannerPorPeriodo)),
      horasPorPeriodoBanner: formulario.value.horasPorPeriodoBanner,
      maximoPeriodosBanner: formulario.value.maximoPeriodosBanner,
    })
    atual.value = comoFormulario(dados)
    formulario.value = comoFormulario(dados)
    aviso.value = 'Valores de divulgação salvos.'
  } catch {
    erro.value = 'Não foi possível salvar os valores. Confira os limites informados.'
  } finally {
    salvando.value = false
  }
}
</script>

<template>
  <form
    class="parametros"
    aria-labelledby="titulo-parametros"
    :aria-busy="carregando || salvando"
    @submit.prevent="salvar"
  >
    <h2 id="titulo-parametros">Valores de divulgação de vagas</h2>
    <p>Estes valores são usados pelo aplicativo Android no resumo do anúncio.</p>
    <p v-if="carregando" role="status">Carregando valores…</p>
    <p v-if="erro" class="erro" role="alert">{{ erro }}</p>
    <div v-if="formulario" class="campos">
      <CampoTexto
        id="preco-push"
        v-model="formulario.precoPushPorData"
        rotulo="Preço por data de push"
        :formatar-entrada="limitarPreco"
        entrada-numerica
        limpar-ao-apagar-ultimo
        :disabled="salvando"
      />
      <CampoTexto
        id="preco-banner"
        v-model="formulario.precoBannerPorPeriodo"
        rotulo="Preço por período de banner"
        :formatar-entrada="limitarPreco"
        entrada-numerica
        limpar-ao-apagar-ultimo
        :disabled="salvando"
      />

      <label for="horas-banner">Horas em cada período de banner</label>
      <input id="horas-banner" v-model.number="formulario.horasPorPeriodoBanner" type="number" min="1" max="168" step="1" required :disabled="salvando" />

      <label for="maximo-periodos">Máximo de períodos de banner</label>
      <input id="maximo-periodos" v-model.number="formulario.maximoPeriodosBanner" type="number" min="1" max="48" step="1" required :disabled="salvando" />
    </div>
    <p v-if="aviso" role="status">{{ aviso }}</p>
    <div v-if="formulario" class="acoes">
      <BotaoBase tipo="submit" :desabilitado="!alterado || !precosValidos || salvando" :carregando="salvando">
        Salvar valores
      </BotaoBase>
    </div>
    <BotaoBase v-else-if="erro" variante="discreto" @click="carregar">Tentar novamente</BotaoBase>
  </form>
</template>

<style scoped>
.parametros,
.campos {
  display: grid;
  gap: var(--espaco-3);
}
.parametros {
  max-width: 40rem;
  margin-bottom: var(--espaco-6);
  padding: var(--espaco-6);
  border: var(--borda-fina) solid var(--cor-borda);
  border-radius: var(--raio-md);
  background: var(--cor-superficie);
}
.campos {
  grid-template-columns: minmax(0, 1fr) minmax(8rem, 12rem);
  align-items: center;
}
.campos :deep(.campo) {
  grid-column: 1 / -1;
}
.campos input {
  width: 100%;
}
.acoes {
  justify-self: start;
}
.erro {
  color: var(--cor-erro);
}
@media (max-width: 32rem) {
  .campos {
    grid-template-columns: 1fr;
  }
}
</style>
