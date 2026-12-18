<script setup lang="ts">
import { ref } from 'vue'
import BotaoBase from '@/components/ui/BotaoBase.vue'
import { ErroApi } from '@/services/clienteHttp'
import { useConfiguracaoApi, type CreditosHcti } from '../services/configuracaoApi'

const props = defineProps<{ ambiente: 'DEV' | 'PROD' }>()
const api = useConfiguracaoApi()
const consultando = ref(false)
const creditos = ref<CreditosHcti>()
const erro = ref('')
const data = new Intl.DateTimeFormat('pt-BR', { timeZone: 'UTC' })

async function consultar() {
  if (consultando.value) return
  consultando.value = true
  creditos.value = undefined
  erro.value = ''
  try {
    creditos.value = await api.consultarCreditosHcti(props.ambiente)
  } catch (falha) {
    erro.value =
      falha instanceof ErroApi && [409, 502, 503].includes(falha.status)
        ? falha.message
        : 'Não foi possível consultar os créditos. Tente novamente.'
  } finally {
    consultando.value = false
  }
}
</script>

<template>
  <div class="consulta">
    <BotaoBase
      variante="discreto"
      :aria-label="`Testar conexão e consultar créditos em ${ambiente}`"
      :carregando="consultando"
      @click="consultar"
    >
      {{ consultando ? 'Consultando…' : 'Testar conexão e consultar créditos' }}
    </BotaoBase>
    <p v-if="erro" role="alert" class="erro">{{ erro }}</p>
    <div role="status" aria-atomic="true">
      <template v-if="creditos">
        <p class="sucesso">Conexão confirmada em {{ ambiente }}.</p>
        <p v-if="creditos.consumidos === null">
          O HCTI ainda não informou o consumo do ciclo atual.
        </p>
        <template v-else>
          <p v-if="creditos.inicio" class="ciclo">
            Ciclo de {{ data.format(new Date(creditos.inicio)) }}
            {{ creditos.fim ? 'a ' + data.format(new Date(creditos.fim)) : 'em andamento' }} (UTC)
          </p>
          <dl>
            <div>
              <dt>Consumidos</dt>
              <dd>{{ creditos.consumidos.toLocaleString('pt-BR') }}</dd>
            </div>
            <div>
              <dt>Saldo estimado</dt>
              <dd>{{ creditos.disponiveis?.toLocaleString('pt-BR') ?? 'Indisponível' }}</dd>
            </div>
          </dl>
          <p v-if="creditos.cota === null">Informe a cota do plano para estimar o saldo.</p>
          <p v-else-if="creditos.disponiveis === 0">O consumo atingiu a cota informada.</p>
        </template>
      </template>
    </div>
  </div>
</template>

<style scoped>
.consulta {
  font-size: var(--fonte-sm);
  overflow-wrap: anywhere;
}
.erro,
.sucesso {
  margin-top: var(--espaco-3);
}
.erro {
  color: var(--cor-erro);
}
.sucesso {
  color: var(--cor-sucesso);
  font-weight: var(--peso-forte);
}
.ciclo {
  margin-top: var(--espaco-1);
}
dl {
  display: flex;
  flex-wrap: wrap;
  gap: var(--espaco-4);
  margin: var(--espaco-3) 0;
  padding: var(--espaco-3);
  border-radius: var(--raio-sm);
  background: var(--cor-fundo);
}
dd {
  margin: 0;
  font-size: var(--fonte-md);
  font-weight: var(--peso-forte);
}
</style>
