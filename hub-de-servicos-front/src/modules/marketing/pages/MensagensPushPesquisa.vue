<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import BotaoBase from '@/components/ui/BotaoBase.vue'
import CabecalhoPagina from '@/components/ui/CabecalhoPagina.vue'
import CampoSelecao from '@/components/ui/CampoSelecao.vue'
import CampoTexto from '@/components/ui/CampoTexto.vue'
import DialogoBase from '@/components/ui/DialogoBase.vue'
import IconeBase from '@/components/ui/IconeBase.vue'
import { ErroApi } from '@/services/clienteHttp'
import type {
  FiltrosMarketing,
  MensagemMarketing,
  Pagina,
  PublicoMarketing,
  StatusDisparoPush,
} from '../contratos'
import { useMarketingApi } from '../services/marketingApi'

const rota = useRoute()
const router = useRouter()
const api = useMarketingApi()
const filtros = reactive<FiltrosMarketing>({ texto: '', publico: '' })
const dados = ref<Pagina<MensagemMarketing>>()
const carregando = ref(true)
const erro = ref('')
const aviso = ref('')
const mensagemParaDisparar = ref<MensagemMarketing>()
const operando = ref(false)
let consultaAtual = 0
const dataFormatada = new Intl.DateTimeFormat('pt-BR', { dateStyle: 'short', timeStyle: 'short' })
const opcoesPublico = [
  { valor: '', texto: 'Todos os públicos' },
  { valor: 'TODOS', texto: 'Todos' },
  { valor: 'EMPRESAS', texto: 'Empresas' },
  { valor: 'TRABALHADORES', texto: 'Trabalhadores' },
] as const

const aplicados = computed<FiltrosMarketing>(() => ({
  texto: typeof rota.query.texto === 'string' ? rota.query.texto : '',
  publico: publicoValido(rota.query.publico),
}))
const paginaAtual = computed(() => {
  const pagina = Number(rota.query.pagina ?? 0)
  return Number.isInteger(pagina) && pagina >= 0 ? pagina : 0
})
const paginas = computed(() =>
  dados.value ? Math.max(1, Math.ceil(dados.value.total / dados.value.tamanho)) : 1,
)

function publicoValido(valor: unknown): FiltrosMarketing['publico'] {
  return valor === 'TODOS' || valor === 'EMPRESAS' || valor === 'TRABALHADORES' ? valor : ''
}

async function carregar() {
  const consulta = ++consultaAtual
  carregando.value = true
  erro.value = ''
  try {
    const resposta = await api.listar(aplicados.value, paginaAtual.value)
    if (consulta !== consultaAtual || rota.name !== 'marketing-mensagens') return
    const ultima = Math.max(0, Math.ceil(resposta.total / resposta.tamanho) - 1)
    if (resposta.pagina > ultima) {
      await navegar(aplicados.value, ultima)
      return
    }
    dados.value = resposta
  } catch (falha) {
    if (consulta === consultaAtual) {
      erro.value =
        falha instanceof ErroApi ? falha.message : 'Não foi possível pesquisar mensagens.'
    }
  } finally {
    if (consulta === consultaAtual) carregando.value = false
  }
}

async function navegar(consulta: FiltrosMarketing, pagina = 0) {
  const destino = {
    name: 'marketing-mensagens',
    query: {
      texto: consulta.texto.trim() || undefined,
      publico: consulta.publico || undefined,
      pagina: pagina ? String(pagina) : undefined,
    },
  }
  if (router.resolve(destino).fullPath === rota.fullPath) {
    Object.assign(filtros, aplicados.value)
    await carregar()
  } else {
    await router.replace(destino)
  }
}

watch(
  () => rota.fullPath,
  () => {
    if (rota.name !== 'marketing-mensagens') return
    Object.assign(filtros, aplicados.value)
    void carregar()
  },
  { immediate: true },
)

async function disparar() {
  const mensagem = mensagemParaDisparar.value
  if (!mensagem || operando.value) return
  operando.value = true
  erro.value = ''
  aviso.value = ''
  try {
    const resultado = await api.disparar(mensagem.id)
    mensagemParaDisparar.value = undefined
    aviso.value = descreverResultado(
      resultado.status,
      resultado.totalDestinatarios,
      resultado.totalAceitos,
      resultado.totalFalhas,
      resultado.erroResumo,
    )
    await carregar()
  } catch (falha) {
    erro.value = falha instanceof ErroApi ? falha.message : 'Não foi possível iniciar o disparo.'
  } finally {
    operando.value = false
  }
}

function descreverResultado(
  status: StatusDisparoPush,
  total: number,
  aceitos: number,
  falhas: number,
  detalhe: string | null,
) {
  if (status === 'SEM_DESTINATARIOS')
    return 'Nenhuma instalação ativa foi encontrada para esse público.'
  if (status === 'ENVIADO') return `Push aceito pelo Firebase para ${aceitos} instalação(ões).`
  if (status === 'PARCIAL')
    return `Envio parcial: ${aceitos} aceitos e ${falhas} falha(s), de ${total} destinatário(s).`
  return (
    detalhe ||
    'O Firebase não aceitou o disparo. Confira as credenciais e a configuração do projeto.'
  )
}

function rotuloPublico(publico: PublicoMarketing) {
  return { TODOS: 'Todos', EMPRESAS: 'Empresas', TRABALHADORES: 'Trabalhadores' }[publico]
}

function rotuloStatus(status: StatusDisparoPush | null) {
  if (!status) return 'Sem disparos'
  return {
    PROCESSANDO: 'Em andamento',
    ENVIADO: 'Enviado',
    PARCIAL: 'Parcial',
    FALHOU: 'Falhou',
    SEM_DESTINATARIOS: 'Sem destinatários',
  }[status]
}
</script>

<template>
  <CabecalhoPagina
    titulo="Marketing"
    descricao="Crie, edite e envie notificações push para o app Android."
  >
    <BotaoBase @click="router.push({ name: 'marketing-mensagem-nova' })">
      <IconeBase nome="mais" :tamanho="18" /> Nova mensagem
    </BotaoBase>
  </CabecalhoPagina>

  <form
    class="filtros"
    aria-label="Pesquisar mensagens de marketing"
    @submit.prevent="navegar(filtros)"
  >
    <div class="filtros__campos">
      <CampoTexto
        id="marketing-filtro-texto"
        v-model="filtros.texto"
        rotulo="Título ou mensagem"
        maxlength="160"
        placeholder="Buscar nas mensagens"
      />
      <CampoSelecao
        id="marketing-filtro-publico"
        v-model="filtros.publico"
        rotulo="Público"
        :opcoes="opcoesPublico"
      />
    </div>
    <div class="filtros__acoes">
      <BotaoBase variante="discreto" @click="navegar({ texto: '', publico: '' })"
        >Limpar filtros</BotaoBase
      >
      <BotaoBase tipo="submit"><IconeBase nome="buscar" :tamanho="18" /> Pesquisar</BotaoBase>
    </div>
  </form>

  <p v-if="aviso" class="aviso" role="status">{{ aviso }}</p>
  <p v-if="erro" class="erro" role="alert">{{ erro }}</p>
  <section class="resultados" aria-labelledby="marketing-resultados" :aria-busy="carregando">
    <div class="resultados__cabecalho">
      <h2 id="marketing-resultados">Mensagens</h2>
      <span v-if="!carregando && dados">{{ dados.total }} mensagens</span>
    </div>
    <p v-if="carregando" class="estado" role="status">Carregando mensagens…</p>
    <div v-else-if="erro && !dados" class="estado">
      <BotaoBase variante="discreto" @click="carregar">Tentar novamente</BotaoBase>
    </div>
    <p v-else-if="!dados?.itens.length" class="estado">Nenhuma mensagem encontrada.</p>
    <template v-else>
      <div class="tabela-rolavel">
        <table>
          <caption class="somente-leitor">
            Mensagens de marketing
          </caption>
          <thead>
            <tr>
              <th scope="col">Mensagem</th>
              <th scope="col">Público</th>
              <th scope="col">Último disparo</th>
              <th scope="col">Resultado</th>
              <th scope="col">Ações</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="mensagem in dados.itens" :key="mensagem.id">
              <th scope="row" data-rotulo="Mensagem">
                <span class="mensagem__titulo">{{ mensagem.titulo }}</span>
                <span class="mensagem__texto">{{ mensagem.conteudo }}</span>
              </th>
              <td data-rotulo="Público">{{ rotuloPublico(mensagem.publico) }}</td>
              <td data-rotulo="Último disparo">
                <time v-if="mensagem.ultimoDisparoEm" :datetime="mensagem.ultimoDisparoEm">
                  {{ dataFormatada.format(new Date(mensagem.ultimoDisparoEm)) }}
                </time>
                <span v-else>—</span>
              </td>
              <td data-rotulo="Resultado">
                {{ rotuloStatus(mensagem.ultimoStatusDisparo) }}
                <small v-if="mensagem.ultimoDisparoEm">
                  {{ mensagem.aceitosUltimoDisparo }}/{{ mensagem.totalUltimoDisparo }} aceitos
                </small>
              </td>
              <td data-rotulo="Ações">
                <div class="acoes">
                  <RouterLink
                    class="acao"
                    :to="{
                      name: 'marketing-mensagem-editar',
                      params: { id: mensagem.id },
                      query: rota.query,
                    }"
                    :aria-label="'Editar mensagem ' + mensagem.titulo"
                    title="Editar e ver histórico"
                    ><IconeBase nome="editar" :tamanho="17"
                  /></RouterLink>
                  <button
                    type="button"
                    class="acao acao--enviar"
                    :disabled="operando || mensagem.ultimoStatusDisparo === 'PROCESSANDO'"
                    :aria-label="'Disparar mensagem ' + mensagem.titulo"
                    title="Disparar push"
                    @click="mensagemParaDisparar = mensagem"
                  >
                    <IconeBase nome="seta" :tamanho="17" />
                  </button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <nav v-if="paginas > 1" class="paginacao" aria-label="Paginação de mensagens">
        <span>Página {{ paginaAtual + 1 }} de {{ paginas }}</span>
        <div class="acoes">
          <BotaoBase
            variante="discreto"
            :desabilitado="paginaAtual === 0"
            @click="navegar(aplicados, paginaAtual - 1)"
            >Anterior</BotaoBase
          >
          <BotaoBase
            variante="discreto"
            :desabilitado="paginaAtual + 1 >= paginas"
            @click="navegar(aplicados, paginaAtual + 1)"
            >Próxima</BotaoBase
          >
        </div>
      </nav>
    </template>
  </section>

  <DialogoBase
    v-if="mensagemParaDisparar"
    titulo="Disparar notificação push"
    :ocupado="operando"
    @fechar="mensagemParaDisparar = undefined"
  >
    <p>
      Enviar <strong>{{ mensagemParaDisparar.titulo }}</strong> para
      <strong>{{ rotuloPublico(mensagemParaDisparar.publico) }}</strong
      >?
    </p>
    <p>
      O público será calculado pelas instalações ativas registradas no backend no momento do envio.
    </p>
    <div class="filtros__acoes">
      <BotaoBase
        variante="discreto"
        :desabilitado="operando"
        @click="mensagemParaDisparar = undefined"
        >Cancelar</BotaoBase
      >
      <BotaoBase :carregando="operando" @click="disparar">Confirmar disparo</BotaoBase>
    </div>
  </DialogoBase>
</template>

<style scoped>
.filtros,
.resultados {
  background: var(--cor-superficie);
  border: var(--borda-fina) solid var(--cor-borda);
  border-radius: var(--raio-md);
  box-shadow: var(--sombra-card);
}
.filtros {
  padding: var(--espaco-5);
  margin-bottom: var(--espaco-6);
}
.filtros__campos {
  display: grid;
  grid-template-columns: minmax(14rem, 2fr) minmax(12rem, 1fr);
  gap: var(--espaco-4);
}
.filtros__acoes,
.acoes {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: var(--espaco-3);
}
.filtros__acoes {
  margin-top: var(--espaco-5);
}
.resultados {
  overflow: hidden;
}
.resultados__cabecalho {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--espaco-4);
  padding: var(--espaco-5);
  border-bottom: var(--borda-fina) solid var(--cor-borda);
}
h2 {
  font-size: var(--fonte-lg);
}
.resultados__cabecalho > span {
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
  vertical-align: middle;
}
thead th {
  color: var(--cor-texto-secundario);
  font-size: var(--fonte-xs);
  font-weight: var(--peso-forte);
  white-space: nowrap;
}
tbody th {
  font-weight: var(--peso-medio);
  min-width: 15rem;
}
tbody td {
  font-size: var(--fonte-sm);
  white-space: nowrap;
}
.mensagem__titulo,
.mensagem__texto,
td small {
  display: block;
}
.mensagem__texto {
  margin-top: var(--espaco-1);
  max-width: 27rem;
  overflow: hidden;
  color: var(--cor-texto-secundario);
  font-size: var(--fonte-xs);
  text-overflow: ellipsis;
  white-space: nowrap;
}
td small {
  margin-top: var(--espaco-1);
  color: var(--cor-texto-secundario);
}
.acao {
  display: grid;
  place-items: center;
  width: 2.5rem;
  height: 2.5rem;
  border: 0;
  border-radius: var(--raio-sm);
  background: transparent;
  color: var(--cor-texto-secundario);
}
.acao:hover:not(:disabled) {
  background: var(--cor-primaria-suave);
  color: var(--cor-primaria-texto);
}
.acao:disabled {
  opacity: 0.5;
}
.acao--enviar {
  color: var(--cor-primaria-texto);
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
  .filtros__campos {
    grid-template-columns: 1fr;
  }
  thead {
    position: absolute;
    width: 1px;
    height: 1px;
    overflow: hidden;
    clip: rect(0, 0, 0, 0);
  }
  table,
  tbody,
  tr,
  th,
  td {
    display: block;
    width: 100%;
  }
  tbody tr {
    padding: var(--espaco-3) var(--espaco-4);
    border-bottom: var(--borda-fina) solid var(--cor-borda);
  }
  tbody th,
  tbody td {
    display: flex;
    justify-content: space-between;
    gap: var(--espaco-4);
    min-width: 0;
    padding: var(--espaco-2) 0;
    border: 0;
    text-align: right;
    white-space: normal;
  }
  tbody th {
    display: block;
    text-align: left;
  }
  td::before {
    content: attr(data-rotulo);
    color: var(--cor-texto-secundario);
    font-size: var(--fonte-xs);
  }
  td[data-rotulo='Ações'] .acoes {
    margin-left: auto;
  }
}
</style>
