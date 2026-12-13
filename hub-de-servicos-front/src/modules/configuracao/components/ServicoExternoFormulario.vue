<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import BotaoBase from '@/components/ui/BotaoBase.vue'
import CampoSelecao from '@/components/ui/CampoSelecao.vue'
import CampoTexto from '@/components/ui/CampoTexto.vue'
import ContasRecebimentoPlataforma from './ContasRecebimentoPlataforma.vue'
import { ErroApi } from '@/services/clienteHttp'
import { useConfiguracaoApi, type ServicoExterno } from '../services/configuracaoApi'

const props = defineProps<{
  servico: string
  titulo: string
  rotulos: Record<string, string>
}>()
const api = useConfiguracaoApi()
const firebaseAndroid = computed(() => props.servico === 'FIREBASE_ANDROID')
const detalhe = ref<ServicoExterno>()
const campos = computed(
  () => detalhe.value?.configuracoes.filter(({ chave }) => props.rotulos[chave]) ?? [],
)
const grupos = computed(() => {
  const prefixo = firebaseAndroid.value ? 'firebase.android' : 'stone'
  return [
    { ambiente: 'dev', titulo: 'Desenvolvimento (DEV)' },
    { ambiente: 'prod', titulo: 'Produção (PROD)' },
  ].map(({ ambiente, titulo }) => ({
    titulo,
    campos: campos.value.filter(({ chave }) => chave.startsWith(`${prefixo}.${ambiente}.`)),
  }))
})
const opcoesEnvio = [
  { valor: 'false', texto: 'Desativado' },
  { valor: 'true', texto: 'Ativado' },
]
const entradas = ref<Record<string, string>>({})
const carregando = ref(false)
const erroConsulta = ref('')
const salvando = ref(false)
const erro = ref('')
const aviso = ref('')
const credenciaisFirebaseSelecionadas = ref<Record<string, string>>({})
const nomesArquivosFirebase = ref<Record<string, string>>({})
const id = (chave: string) => `servico-${chave.toLowerCase().replace(/[_.]/g, '-')}`

async function carregar() {
  carregando.value = true
  erroConsulta.value = ''
  detalhe.value = undefined
  entradas.value = {}
  credenciaisFirebaseSelecionadas.value = {}
  nomesArquivosFirebase.value = {}
  try {
    const servico = await api.consultarServico(props.servico)
    entradas.value = Object.fromEntries(
      servico.configuracoes.map(({ chave, valor }) => [chave, valor ?? '']),
    )
    detalhe.value = servico
  } catch {
    erroConsulta.value = 'Não foi possível consultar as configurações deste serviço.'
  } finally {
    carregando.value = false
  }
}

onMounted(carregar)

async function selecionarContaServico(evento: Event, chave: string) {
  const input = evento.currentTarget as HTMLInputElement
  const arquivo = input.files?.[0]
  if (!arquivo) return
  erro.value = ''
  aviso.value = ''
  try {
    if (arquivo.size > 16_384) {
      throw new Error('O arquivo JSON deve ter no máximo 16 KB.')
    }
    let conta: unknown
    try {
      conta = JSON.parse(await arquivo.text())
    } catch {
      throw new Error('O arquivo selecionado não contém um JSON válido.')
    }
    if (conta === null || typeof conta !== 'object' || Array.isArray(conta)) {
      throw new Error('Selecione o JSON de uma conta de serviço Firebase.')
    }
    const dados = conta as Record<string, unknown>
    if (
      dados.type !== 'service_account' ||
      typeof dados.project_id !== 'string' ||
      typeof dados.client_email !== 'string' ||
      typeof dados.private_key !== 'string' ||
      !dados.private_key.includes('-----BEGIN PRIVATE KEY-----')
    ) {
      throw new Error(
        'O arquivo selecionado não parece ser uma chave de conta de serviço Firebase.',
      )
    }
    const chaveProjeto = chave.replace(/serviceAccountJson$/, 'projectId')
    const projetoConfigurado = entradas.value[chaveProjeto]?.trim() ?? ''
    if (dados.project_id !== projetoConfigurado) {
      throw new Error(
        'A chave pertence a outro projeto Firebase. Confira o ID do projeto deste ambiente.',
      )
    }
    credenciaisFirebaseSelecionadas.value = {
      ...credenciaisFirebaseSelecionadas.value,
      [chave]: JSON.stringify(dados),
    }
    nomesArquivosFirebase.value = { ...nomesArquivosFirebase.value, [chave]: arquivo.name }
  } catch (falha) {
    erro.value = falha instanceof Error ? falha.message : 'Não foi possível ler o arquivo JSON.'
  } finally {
    input.value = ''
  }
}

const alteracoes = computed(() => {
  const valores: Record<string, string> = {}
  for (const campo of campos.value) {
    if (campo.status !== 'ATIVO') continue
    if (firebaseAndroid.value && campo.chave.endsWith('.serviceAccountJson')) {
      const json = credenciaisFirebaseSelecionadas.value[campo.chave]
      if (json) valores[campo.chave] = json
      continue
    }
    const valor = entradas.value[campo.chave]?.trim() ?? ''
    if ((!campo.sensivel || valor !== '') && valor !== (campo.valor ?? '')) {
      valores[campo.chave] = valor
    }
  }
  return valores
})

async function salvar() {
  if (salvando.value || Object.keys(alteracoes.value).length === 0) return
  aviso.value = ''
  erro.value = ''
  salvando.value = true
  try {
    await api.atualizarServico(props.servico, alteracoes.value)
    aviso.value = 'Configurações salvas.'
    await carregar()
  } catch (falha) {
    erro.value = 'Não foi possível salvar as configurações do serviço.'
    if (falha instanceof ErroApi && falha.status === 400) {
      erro.value = firebaseAndroid.value
        ? 'Confira o ID do projeto e se a chave de serviço pertence ao mesmo projeto.'
        : 'Confira os dados informados para este ambiente.'
    }
    if (falha instanceof ErroApi && falha.status === 503) {
      erro.value =
        'Não foi possível criptografar a credencial. Verifique a chave mestra configurada no backend.'
    }
  } finally {
    salvando.value = false
  }
}
</script>

<template>
  <form
    class="servico"
    :aria-labelledby="id(servico)"
    :aria-busy="carregando || salvando"
    @submit.prevent="salvar"
  >
    <h3 :id="id(servico)">{{ titulo }}</h3>
    <p v-if="carregando" role="status">Carregando configurações…</p>
    <p v-if="erroConsulta" class="erro" role="alert">{{ erroConsulta }}</p>
    <div v-if="erroConsulta">
      <BotaoBase variante="discreto" @click="carregar">Tentar novamente</BotaoBase>
    </div>
    <div v-for="grupo in grupos" v-show="grupo.campos.length" :key="grupo.titulo" class="grupo">
      <h4 v-if="grupo.titulo">{{ grupo.titulo }}</h4>
      <div v-for="campo in grupo.campos" :key="campo.chave" class="configuracao-campo">
        <CampoSelecao
          v-if="firebaseAndroid && campo.chave.endsWith('.enabled')"
          :id="id(campo.chave)"
          v-model="entradas[campo.chave]"
          :rotulo="rotulos[campo.chave] ?? 'Configuração'"
          :opcoes="opcoesEnvio"
          :disabled="salvando || campo.status !== 'ATIVO'"
        />
        <div
          v-else-if="
            firebaseAndroid && campo.sensivel && campo.chave.endsWith('.serviceAccountJson')
          "
        >
          <label :for="id(campo.chave)">{{
            rotulos[campo.chave] ?? 'Conta de serviço Firebase'
          }}</label>
          <input
            :id="id(campo.chave)"
            type="file"
            accept=".json,application/json"
            :disabled="salvando || campo.status !== 'ATIVO'"
            :aria-describedby="id(campo.chave) + '-estado'"
            @change="selecionarContaServico($event, campo.chave)"
          />
          <p :id="id(campo.chave) + '-estado'" class="estado" role="status">
            {{
              nomesArquivosFirebase[campo.chave] ??
              (campo.configurada
                ? 'Credencial configurada. Selecione um JSON para substituí-la.'
                : 'Credencial não configurada.')
            }}
          </p>
        </div>
        <CampoTexto
          v-else
          :id="id(campo.chave)"
          v-model="entradas[campo.chave]"
          :rotulo="rotulos[campo.chave] ?? 'Configuração'"
          tipo="text"
          autocomplete="off"
          autocapitalize="off"
          autocorrect="off"
          :descricao="campo.sensivel ? id(campo.chave) + '-estado' : undefined"
          :disabled="salvando"
          :readonly="
            campo.status !== 'ATIVO' ||
            (servico === 'STONE' && campo.chave.endsWith('.recipientMaster'))
          "
          maxlength="2048"
          spellcheck="false"
        />
        <p v-if="campo.sensivel" :id="id(campo.chave) + '-estado'" class="estado">
          {{ campo.configurada ? 'Credencial configurada' : 'Credencial não configurada' }}
        </p>
      </div>
    </div>
    <ContasRecebimentoPlataforma v-if="servico === 'STONE' && detalhe && campos.length" />
    <p
      v-if="
        servico === 'STONE' &&
        detalhe &&
        !campos.some(({ chave }) => chave === 'stone.prod.secretKey')
      "
      class="estado"
    >
      A chave secreta de produção ficará disponível quando o servidor liberar essa configuração.
    </p>
    <p v-if="servico === 'STONE' && detalhe" class="estado">
      Para substituir uma chave secreta, informe a nova chave. Deixar o campo vazio mantém a chave
      salva.
    </p>
    <p v-if="firebaseAndroid && detalhe && campos.length" class="estado">
      As chaves JSON são armazenadas criptografadas. O painel exibe apenas se há credencial
      cadastrada.
    </p>
    <p v-if="firebaseAndroid && detalhe && !campos.length" class="erro" role="alert">
      Configurações do Firebase indisponíveis.
    </p>
    <p v-if="erro" class="erro" role="alert">{{ erro }}</p>
    <p v-if="aviso" role="status">{{ aviso }}</p>
    <div v-if="detalhe && campos.length">
      <BotaoBase
        tipo="submit"
        :desabilitado="Object.keys(alteracoes).length === 0"
        :carregando="salvando"
      >
        Salvar configurações
      </BotaoBase>
    </div>
  </form>
</template>

<style scoped>
.servico,
.grupo,
.configuracao-campo {
  display: grid;
  gap: var(--espaco-2);
}
.servico {
  gap: var(--espaco-4);
  padding: var(--espaco-6);
  border: var(--borda-fina) solid var(--cor-borda);
  border-radius: var(--raio-md);
  background: var(--cor-superficie);
}
.estado {
  color: var(--cor-texto-secundario);
  font-size: var(--fonte-sm);
}
.erro {
  color: var(--cor-erro);
}
</style>
