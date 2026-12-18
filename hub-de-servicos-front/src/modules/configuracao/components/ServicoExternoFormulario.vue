<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import BotaoBase from '@/components/ui/BotaoBase.vue'
import CampoSelecao from '@/components/ui/CampoSelecao.vue'
import CampoTexto from '@/components/ui/CampoTexto.vue'
import ContasRecebimentoPlataforma from './ContasRecebimentoPlataforma.vue'
import ConsultaCreditosHcti from './ConsultaCreditosHcti.vue'
import { ErroApi } from '@/services/clienteHttp'
import { useConfiguracaoApi, type ServicoExterno } from '../services/configuracaoApi'

const props = defineProps<{
  servico: string
  titulo: string
  rotulos: Record<string, string>
}>()
const api = useConfiguracaoApi()
const firebaseAndroid = computed(() => props.servico === 'FIREBASE_ANDROID')
const hcti = computed(() => props.servico === 'HTML_CSS_TO_IMAGE')
const detalhe = ref<ServicoExterno>()
const campos = computed(
  () => detalhe.value?.configuracoes.filter(({ chave }) => props.rotulos[chave]) ?? [],
)
const grupos = computed(() => {
  const prefixo = hcti.value ? 'hcti' : firebaseAndroid.value ? 'firebase.android' : 'stone'
  return (['DEV', 'PROD'] as const).map((ambiente) => {
    const inicio = `${prefixo}.${ambiente.toLowerCase()}.`
    const itens = campos.value.filter(({ chave }) => chave.startsWith(inicio))
    if (hcti.value) {
      const ordem = ['enabled', 'apiId', 'apiKey', 'creditLimit']
      itens.sort(
        (a, b) =>
          ordem.indexOf(a.chave.slice(inicio.length)) - ordem.indexOf(b.chave.slice(inicio.length)),
      )
    }
    return {
      ambiente,
      titulo: ambiente === 'DEV' ? 'Desenvolvimento (DEV)' : 'Produção (PROD)',
      inicio,
      campos: itens,
    }
  })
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

const errosHcti = computed(() => {
  const erros: Record<string, string> = {}
  if (!hcti.value) return erros
  for (const { inicio, campos } of grupos.value) {
    const ativa = entradas.value[inicio + 'enabled'] === 'true'
    const id = entradas.value[inicio + 'apiId']?.trim()
    const chave = entradas.value[inicio + 'apiKey']?.trim()
    const cota = entradas.value[inicio + 'creditLimit']?.trim()
    const salva = campos.some((c) => c.chave === inicio + 'apiKey' && c.configurada)
    if (ativa && !id) erros[inicio + 'apiId'] = 'Informe o API ID para ativar o serviço.'
    if (id && (!/^[!-~]{1,256}$/.test(id) || id.includes(':')))
      erros[inicio + 'apiId'] = 'Confira o formato do API ID.'
    if (ativa && !salva && !chave)
      erros[inicio + 'apiKey'] = 'Informe a API Key para ativar o serviço.'
    if (chave && !/^[!-~]{1,2048}$/.test(chave))
      erros[inicio + 'apiKey'] = 'Confira o formato da API Key.'
    if (cota && !/^[1-9][0-9]{0,8}$/.test(cota))
      erros[inicio + 'creditLimit'] = 'Use um inteiro positivo de até 9 dígitos ou deixe em branco.'
  }
  return erros
})
const podeSalvar = computed(
  () => Object.keys(alteracoes.value).length > 0 && !Object.keys(errosHcti.value).length,
)

async function salvar() {
  if (salvando.value || !podeSalvar.value) return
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
    <p v-if="hcti" class="estado">
      A geração de banners requer <code>images:create</code>. A consulta de créditos usa
      <code>usage:read</code> e não gera imagens. Informe a cota do plano para estimar o saldo.
      Chaves da mesma organização compartilham os créditos.
    </p>
    <p v-if="carregando" role="status">Carregando configurações…</p>
    <p v-if="erroConsulta" class="erro" role="alert">{{ erroConsulta }}</p>
    <div v-if="erroConsulta">
      <BotaoBase variante="discreto" @click="carregar">Tentar novamente</BotaoBase>
    </div>
    <p v-if="hcti && detalhe && campos.length !== 8" class="erro" role="alert">
      Configuração do HCTI incompleta. Verifique a migração do banco de dados.
    </p>
    <div :class="hcti ? 'ambientes-hcti' : 'grupos'">
      <div
        v-for="grupo in grupos"
        v-show="grupo.campos.length"
        :key="grupo.titulo"
        class="grupo"
        role="group"
        :aria-labelledby="id(grupo.inicio + 'titulo')"
      >
        <h4 :id="id(grupo.inicio + 'titulo')">{{ grupo.titulo }}</h4>
        <div v-for="campo in grupo.campos" :key="campo.chave" class="configuracao-campo">
          <CampoSelecao
            v-if="(firebaseAndroid || hcti) && campo.chave.endsWith('.enabled')"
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
            :tipo="hcti && campo.sensivel ? 'password' : 'text'"
            :autocomplete="hcti && campo.sensivel ? 'new-password' : 'off'"
            :entrada-numerica="campo.chave.endsWith('.creditLimit')"
            :erro="errosHcti[campo.chave]"
            autocapitalize="off"
            autocorrect="off"
            :descricao="campo.sensivel ? id(campo.chave) + '-estado' : undefined"
            :disabled="salvando"
            :readonly="
              campo.status !== 'ATIVO' ||
              (servico === 'STONE' && campo.chave.endsWith('.recipientMaster'))
            "
            :maxlength="campo.chave.endsWith('.creditLimit') ? 9 : 2048"
            spellcheck="false"
          />
          <p v-if="campo.sensivel" :id="id(campo.chave) + '-estado'" class="estado">
            <template v-if="hcti && campo.configurada">
              Credencial configurada. Deixe em branco para manter a chave salva.
            </template>
            <template v-else>
              {{ campo.configurada ? 'Credencial configurada' : 'Credencial não configurada' }}
            </template>
          </p>
        </div>
        <template v-if="hcti && grupo.campos.length === 4">
          <p v-if="grupo.campos.some((c) => c.chave in alteracoes)" class="estado">
            Salve as alterações antes de testar a conexão.
          </p>
          <ConsultaCreditosHcti
            v-else-if="entradas[grupo.inicio + 'enabled'] === 'true' && !salvando"
            :ambiente="grupo.ambiente"
          />
          <p v-else-if="!salvando" class="estado">
            Ative e salve o serviço para consultar os créditos.
          </p>
        </template>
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
    <p v-if="aviso && !Object.keys(alteracoes).length" role="status">{{ aviso }}</p>
    <div v-if="detalhe && campos.length">
      <BotaoBase tipo="submit" :desabilitado="!podeSalvar" :carregando="salvando">
        Salvar configurações
      </BotaoBase>
    </div>
  </form>
</template>

<style scoped>
.grupos {
  display: contents;
}
.ambientes-hcti {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 20rem), 1fr));
  gap: var(--espaco-6);
  align-items: start;
}
.ambientes-hcti .grupo {
  min-width: 0;
  gap: var(--espaco-3);
}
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
