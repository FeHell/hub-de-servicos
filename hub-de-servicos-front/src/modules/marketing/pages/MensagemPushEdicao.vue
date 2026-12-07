<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import BotaoBase from '@/components/ui/BotaoBase.vue'
import CabecalhoPagina from '@/components/ui/CabecalhoPagina.vue'
import CampoSelecao from '@/components/ui/CampoSelecao.vue'
import CampoTexto from '@/components/ui/CampoTexto.vue'
import DialogoBase from '@/components/ui/DialogoBase.vue'
import { ErroApi } from '@/services/clienteHttp'
import type {
  DadosMensagemMarketing,
  DisparoPush,
  Pagina,
  PublicoMarketing,
  StatusDisparoPush,
} from '../contratos'
import { useMarketingApi } from '../services/marketingApi'

const rota = useRoute()
const router = useRouter()
const api = useMarketingApi()
const dados = reactive<DadosMensagemMarketing>({ titulo: '', conteudo: '', publico: 'TODOS' })
const carregando = ref(false)
const salvando = ref(false)
const enviando = ref(false)
const erro = ref('')
const aviso = ref('')
const confirmarEnvio = ref(false)
const historico = ref<Pagina<DisparoPush>>()
const paginaHistorico = ref(0)
const id = computed(() => (typeof rota.params.id === 'string' ? rota.params.id : ''))
const novaMensagem = computed(() => rota.name === 'marketing-mensagem-nova')
const dataFormatada = new Intl.DateTimeFormat('pt-BR', { dateStyle: 'short', timeStyle: 'short' })
const opcoesPublico = [
  { valor: 'TODOS', texto: 'Todos os usuários com instalação ativa' },
  { valor: 'EMPRESAS', texto: 'Empresas' },
  { valor: 'TRABALHADORES', texto: 'Trabalhadores' },
] as const

watch(
  () => [rota.name, id.value] as const,
  async () => {
    erro.value = ''
    aviso.value = ''
    historico.value = undefined
    if (novaMensagem.value) {
      Object.assign(dados, { titulo: '', conteudo: '', publico: 'TODOS' })
      return
    }
    if (!id.value) return
    carregando.value = true
    try {
      const mensagem = await api.consultar(id.value)
      if (id.value !== mensagem.id) return
      Object.assign(dados, {
        titulo: mensagem.titulo,
        conteudo: mensagem.conteudo,
        publico: mensagem.publico,
      })
      await carregarHistorico(0)
    } catch (falha) {
      erro.value =
        falha instanceof ErroApi ? falha.message : 'Não foi possível carregar a mensagem.'
    } finally {
      carregando.value = false
    }
  },
  { immediate: true },
)

async function carregarHistorico(pagina = paginaHistorico.value) {
  if (!id.value) return
  try {
    historico.value = await api.historico(id.value, pagina)
    paginaHistorico.value = historico.value.pagina
  } catch (falha) {
    erro.value = falha instanceof ErroApi ? falha.message : 'Não foi possível carregar o histórico.'
  }
}

async function salvar() {
  if (salvando.value) return
  salvando.value = true
  erro.value = ''
  aviso.value = ''
  const payload = {
    titulo: dados.titulo.trim(),
    conteudo: dados.conteudo.trim(),
    publico: dados.publico,
  }
  try {
    if (novaMensagem.value) {
      const criada = await api.criar(payload)
      await router.replace({ name: 'marketing-mensagem-editar', params: { id: criada.id } })
      aviso.value = 'Mensagem criada. Revise o conteúdo e dispare quando estiver pronto.'
    } else {
      await api.atualizar(id.value, payload)
      aviso.value = 'Mensagem atualizada.'
    }
  } catch (falha) {
    erro.value = falha instanceof ErroApi ? falha.message : 'Não foi possível salvar a mensagem.'
  } finally {
    salvando.value = false
  }
}

async function disparar() {
  if (!id.value || enviando.value) return
  enviando.value = true
  erro.value = ''
  aviso.value = ''
  try {
    // Salva primeiro para garantir que a cópia enviada seja a que está visível no formulário.
    await api.atualizar(id.value, {
      titulo: dados.titulo.trim(),
      conteudo: dados.conteudo.trim(),
      publico: dados.publico,
    })
    const resultado = await api.disparar(id.value)
    confirmarEnvio.value = false
    aviso.value = descreverResultado(resultado)
    await carregarHistorico(0)
  } catch (falha) {
    erro.value = falha instanceof ErroApi ? falha.message : 'Não foi possível concluir o disparo.'
  } finally {
    enviando.value = false
  }
}

function descreverResultado(resultado: DisparoPush) {
  if (resultado.status === 'SEM_DESTINATARIOS')
    return 'Nenhuma instalação ativa foi encontrada para esse público.'
  if (resultado.status === 'ENVIADO')
    return `Push aceito pelo Firebase para ${resultado.totalAceitos} instalação(ões).`
  if (resultado.status === 'PARCIAL')
    return `Envio parcial: ${resultado.totalAceitos} aceitos e ${resultado.totalFalhas} falha(s).`
  return resultado.erroResumo || 'O Firebase não aceitou o disparo.'
}

function rotuloPublico(publico: PublicoMarketing) {
  return { TODOS: 'Todos', EMPRESAS: 'Empresas', TRABALHADORES: 'Trabalhadores' }[publico]
}

function rotuloStatus(status: StatusDisparoPush) {
  return {
    PROCESSANDO: 'Em andamento',
    ENVIADO: 'Enviado',
    PARCIAL: 'Parcial',
    FALHOU: 'Falhou',
    SEM_DESTINATARIOS: 'Sem destinatários',
  }[status]
}

const totalPaginasHistorico = computed(() =>
  historico.value ? Math.max(1, Math.ceil(historico.value.total / historico.value.tamanho)) : 1,
)
</script>

<template>
  <CabecalhoPagina
    :titulo="novaMensagem ? 'Nova mensagem push' : 'Editar mensagem push'"
    descricao="O histórico preserva cada conteúdo e público exatamente como foram enviados."
  />

  <p v-if="aviso" class="aviso" role="status">{{ aviso }}</p>
  <p v-if="erro" class="erro" role="alert">{{ erro }}</p>
  <p v-if="carregando" class="estado" role="status">Carregando mensagem…</p>

  <form v-else class="formulario" aria-label="Formulário de mensagem push" @submit.prevent="salvar">
    <CampoTexto
      id="marketing-titulo"
      v-model="dados.titulo"
      rotulo="Título"
      maxlength="120"
      required
    />
    <div class="campo">
      <label for="marketing-conteudo">Mensagem</label>
      <textarea
        id="marketing-conteudo"
        v-model="dados.conteudo"
        maxlength="500"
        rows="5"
        required
      />
      <small>{{ dados.conteudo.length }}/500 caracteres</small>
    </div>
    <CampoSelecao
      id="marketing-publico"
      v-model="dados.publico"
      rotulo="Público"
      :opcoes="opcoesPublico"
    />
    <p class="ajuda">
      A seleção considera instalações Android ativas vinculadas a usuários ativos.
    </p>
    <div class="acoes-formulario">
      <BotaoBase variante="discreto" @click="router.push({ name: 'marketing-mensagens' })"
        >Voltar</BotaoBase
      >
      <BotaoBase
        v-if="!novaMensagem"
        variante="discreto"
        :desabilitado="salvando || enviando"
        @click="confirmarEnvio = true"
        >Disparar push</BotaoBase
      >
      <BotaoBase tipo="submit" :carregando="salvando">Salvar mensagem</BotaoBase>
    </div>
  </form>

  <section v-if="!novaMensagem && !carregando" class="historico" aria-labelledby="titulo-historico">
    <div class="historico__cabecalho">
      <div>
        <h2 id="titulo-historico">Histórico de disparos</h2>
        <p>O conteúdo de cada disparo fica preservado, mesmo após a edição da mensagem.</p>
      </div>
      <span v-if="historico">{{ historico.total }} disparos</span>
    </div>
    <p v-if="!historico?.itens.length" class="estado">Esta mensagem ainda não foi disparada.</p>
    <div v-else class="tabela-rolavel">
      <table>
        <caption class="somente-leitor">
          Histórico de disparos da mensagem
        </caption>
        <thead>
          <tr>
            <th scope="col">Data</th>
            <th scope="col">Público</th>
            <th scope="col">Estado</th>
            <th scope="col">Aceitos</th>
            <th scope="col">Falhas</th>
            <th scope="col">Conteúdo enviado</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="disparo in historico.itens" :key="disparo.id">
            <td>
              <time :datetime="disparo.solicitadoEm">{{
                dataFormatada.format(new Date(disparo.solicitadoEm))
              }}</time>
            </td>
            <td>{{ rotuloPublico(disparo.publico) }}</td>
            <td>
              {{ rotuloStatus(disparo.status)
              }}<small v-if="disparo.erroResumo">{{ disparo.erroResumo }}</small>
            </td>
            <td>{{ disparo.totalAceitos }}/{{ disparo.totalDestinatarios }}</td>
            <td>{{ disparo.totalFalhas }}</td>
            <td>
              <strong>{{ disparo.titulo }}</strong
              ><small>{{ disparo.conteudo }}</small>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
    <nav v-if="totalPaginasHistorico > 1" class="paginacao" aria-label="Paginação do histórico">
      <span>Página {{ paginaHistorico + 1 }} de {{ totalPaginasHistorico }}</span>
      <div class="acoes-formulario">
        <BotaoBase
          variante="discreto"
          :desabilitado="paginaHistorico === 0"
          @click="carregarHistorico(paginaHistorico - 1)"
          >Anterior</BotaoBase
        >
        <BotaoBase
          variante="discreto"
          :desabilitado="paginaHistorico + 1 >= totalPaginasHistorico"
          @click="carregarHistorico(paginaHistorico + 1)"
          >Próxima</BotaoBase
        >
      </div>
    </nav>
  </section>

  <DialogoBase
    v-if="confirmarEnvio"
    titulo="Confirmar disparo"
    :ocupado="enviando"
    @fechar="confirmarEnvio = false"
  >
    <p>
      Enviar <strong>{{ dados.titulo || 'Mensagem sem título' }}</strong> para
      <strong>{{ rotuloPublico(dados.publico) }}</strong
      >?
    </p>
    <p>O backend salvará uma cópia desta mensagem no histórico antes de concluir o envio.</p>
    <div class="acoes-formulario">
      <BotaoBase variante="discreto" :desabilitado="enviando" @click="confirmarEnvio = false"
        >Cancelar</BotaoBase
      >
      <BotaoBase
        :carregando="enviando"
        :desabilitado="!dados.titulo.trim() || !dados.conteudo.trim()"
        @click="disparar"
        >Confirmar disparo</BotaoBase
      >
    </div>
  </DialogoBase>
</template>

<style scoped>
.formulario,
.historico {
  padding: var(--espaco-6);
  margin-bottom: var(--espaco-6);
  background: var(--cor-superficie);
  border: var(--borda-fina) solid var(--cor-borda);
  border-radius: var(--raio-md);
  box-shadow: var(--sombra-card);
}
.formulario {
  display: grid;
  gap: var(--espaco-5);
}
.campo {
  display: grid;
  gap: var(--espaco-2);
}
.campo label {
  font-size: var(--fonte-sm);
  font-weight: var(--peso-forte);
}
textarea {
  width: 100%;
  resize: vertical;
  border: var(--borda-fina) solid var(--cor-borda);
  border-radius: var(--raio-sm);
  padding: var(--espaco-4);
  background: var(--cor-superficie);
  color: var(--cor-texto);
  font: inherit;
  line-height: 1.5;
}
textarea:focus {
  outline: 3px solid var(--cor-primaria-suave);
  border-color: var(--cor-primaria-texto);
}
.campo small,
.ajuda,
.historico__cabecalho p,
td small {
  color: var(--cor-texto-secundario);
  font-size: var(--fonte-xs);
}
.acoes-formulario {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: var(--espaco-3);
}
.historico {
  padding: 0;
  overflow: hidden;
}
.historico__cabecalho {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: var(--espaco-4);
  padding: var(--espaco-5);
  border-bottom: var(--borda-fina) solid var(--cor-borda);
}
h2 {
  font-size: var(--fonte-lg);
}
.historico__cabecalho p {
  margin-top: var(--espaco-2);
}
.historico__cabecalho > span {
  flex-shrink: 0;
  color: var(--cor-texto-secundario);
  font-size: var(--fonte-sm);
}
.estado {
  padding: var(--espaco-8);
  text-align: center;
  color: var(--cor-texto-secundario);
}
.tabela-rolavel {
  overflow-x: auto;
}
table {
  width: 100%;
  border-collapse: collapse;
  text-align: left;
}
th,
td {
  padding: var(--espaco-4) var(--espaco-5);
  border-bottom: var(--borda-fina) solid var(--cor-borda);
  vertical-align: top;
}
thead th {
  color: var(--cor-texto-secundario);
  font-size: var(--fonte-xs);
  white-space: nowrap;
}
tbody td {
  font-size: var(--fonte-sm);
}
td small {
  display: block;
  margin-top: var(--espaco-1);
  max-width: 22rem;
  white-space: normal;
}
.paginacao {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--espaco-4);
  padding: var(--espaco-4) var(--espaco-5);
}
.paginacao > span {
  color: var(--cor-texto-secundario);
  font-size: var(--fonte-sm);
}
.aviso,
.erro {
  margin-bottom: var(--espaco-5);
  padding: var(--espaco-3) var(--espaco-4);
  border-radius: var(--raio-sm);
}
.aviso {
  background: var(--cor-primaria-suave);
  color: var(--cor-sucesso);
}
.erro {
  background: var(--cor-erro-fundo);
  color: var(--cor-erro);
}
.somente-leitor {
  position: absolute;
  width: 1px;
  height: 1px;
  padding: 0;
  margin: -1px;
  overflow: hidden;
  clip: rect(0, 0, 0, 0);
  white-space: nowrap;
  border: 0;
}
@media (max-width: 760px) {
  .formulario,
  .historico {
    padding: var(--espaco-4);
  }
  .historico {
    padding: 0;
  }
  .acoes-formulario {
    flex-wrap: wrap;
  }
}
</style>
