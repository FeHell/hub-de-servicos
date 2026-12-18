<script setup lang="ts">
import { onMounted, ref } from 'vue'
import BotaoBase from '@/components/ui/BotaoBase.vue'
import CabecalhoPagina from '@/components/ui/CabecalhoPagina.vue'
import AmbienteGlobalFormulario from '../components/AmbienteGlobalFormulario.vue'
import MonitorServicosFormulario from '../components/MonitorServicosFormulario.vue'
import ParametrosAnuncioFormulario from '../components/ParametrosAnuncioFormulario.vue'
import ServicoExternoFormulario from '../components/ServicoExternoFormulario.vue'
import { useConfiguracaoApi, type ServicoExterno } from '../services/configuracaoApi'

const api = useConfiguracaoApi()
const servicos = ref<ServicoExterno[]>([])
const carregandoServicos = ref(false)
const erroServicos = ref('')
const titulos: Record<string, string> = {
  STONE: 'Stone / Pagar.me — Integração financeira',
  FIREBASE_ANDROID: 'Firebase Cloud Messaging (Android)',
  HTML_CSS_TO_IMAGE: 'HTML/CSS to Image',
}
const campos: Record<string, string> = {
  'stone.dev.accountId': 'ID da conta',
  'stone.dev.publicKey': 'Chave pública',
  'stone.dev.secretKey': 'Chave secreta de testes',
  'stone.dev.recipientMaster': 'Recebedor principal (gerenciado pela conta abaixo)',
  'stone.prod.accountId': 'ID da conta',
  'stone.prod.publicKey': 'Chave pública',
  'stone.prod.secretKey': 'Chave secreta',
  'stone.prod.recipientMaster': 'Recebedor principal (gerenciado pela conta abaixo)',
  'firebase.android.dev.projectId': 'ID do projeto Firebase',
  'firebase.android.dev.enabled': 'Envio de notificações',
  'firebase.android.dev.serviceAccountJson': 'Chave JSON da conta de serviço',
  'firebase.android.prod.projectId': 'ID do projeto Firebase',
  'firebase.android.prod.enabled': 'Envio de notificações',
  'firebase.android.prod.serviceAccountJson': 'Chave JSON da conta de serviço',
  'hcti.dev.enabled': 'Serviço',
  'hcti.dev.apiId': 'API ID',
  'hcti.dev.apiKey': 'API Key',
  'hcti.dev.creditLimit': 'Cota de créditos por ciclo (opcional)',
  'hcti.prod.enabled': 'Serviço',
  'hcti.prod.apiId': 'API ID',
  'hcti.prod.apiKey': 'API Key',
  'hcti.prod.creditLimit': 'Cota de créditos por ciclo (opcional)',
}

async function carregarServicos() {
  carregandoServicos.value = true
  erroServicos.value = ''
  try {
    servicos.value = await api.listarServicos()
  } catch {
    erroServicos.value = 'Não foi possível carregar os serviços externos.'
  } finally {
    carregandoServicos.value = false
  }
}

onMounted(() => {
  void carregarServicos()
})
</script>

<template>
  <CabecalhoPagina
    titulo="Sistema"
    descricao="Gerencie o ambiente, os valores de divulgação e os serviços externos."
  />

  <AmbienteGlobalFormulario />
  <MonitorServicosFormulario />
  <ParametrosAnuncioFormulario />

  <section class="servicos" aria-labelledby="titulo-servicos" :aria-busy="carregandoServicos">
    <h2 id="titulo-servicos">Serviços externos</h2>
    <p v-if="carregandoServicos" role="status">Carregando serviços…</p>
    <p v-if="erroServicos" class="erro" role="alert">{{ erroServicos }}</p>
    <BotaoBase v-if="erroServicos" variante="discreto" @click="carregarServicos">
      Tentar novamente
    </BotaoBase>
    <ServicoExternoFormulario
      v-for="servico in servicos"
      :key="servico.servico"
      :servico="servico.servico"
      :titulo="titulos[servico.servico] ?? 'Serviço externo'"
      :rotulos="campos"
    />
  </section>
</template>

<style scoped>
.servicos {
  display: grid;
  gap: var(--espaco-4);
  margin-top: var(--espaco-6);
  /* max-width: 40rem; */
}
.erro {
  color: var(--cor-erro);
}
</style>
