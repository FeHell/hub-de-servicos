<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import BotaoBase from '@/components/ui/BotaoBase.vue'
import CabecalhoPagina from '@/components/ui/CabecalhoPagina.vue'
import CampoTexto from '@/components/ui/CampoTexto.vue'
import DialogoBase from '@/components/ui/DialogoBase.vue'
import IconeBase from '@/components/ui/IconeBase.vue'
import { traduzirEnum } from '@/shared/traducoes/enums'
import { ErroApi } from '@/services/clienteHttp'
import type { CredenciamentoResumo, FiltrosCredenciamento } from '../contratos'
import { useCredenciamentosApi } from '../services/credenciamentosApi'

const rota = useRoute()
const router = useRouter()
const api = useCredenciamentosApi()
const filtros = reactive<FiltrosCredenciamento>({ nome: '', telefone: '' })
const dados = ref<{
  itens: CredenciamentoResumo[]
  pagina: number
  tamanho: number
  total: number
}>()
const carregando = ref(true)
const erro = ref('')
const aviso = ref('')
const registroParaExcluir = ref<CredenciamentoResumo>()
const registroParaSubmeter = ref<CredenciamentoResumo>()
const operando = ref(false)
let consultaAtual = 0
const dataFormatada = new Intl.DateTimeFormat('pt-BR')

const aplicados = computed<FiltrosCredenciamento>(() => ({
  nome: typeof rota.query.nome === 'string' ? rota.query.nome : '',
  telefone: typeof rota.query.telefone === 'string' ? rota.query.telefone : '',
}))
const paginaAtual = computed(() => {
  const pagina = Number(rota.query.pagina ?? 0)
  return Number.isInteger(pagina) && pagina >= 0 ? pagina : 0
})
const paginas = computed(() =>
  dados.value ? Math.max(1, Math.ceil(dados.value.total / dados.value.tamanho)) : 1,
)

async function carregar() {
  const consulta = ++consultaAtual
  carregando.value = true
  erro.value = ''
  try {
    const resposta = await api.listar(aplicados.value, paginaAtual.value)
    if (consulta !== consultaAtual || rota.name !== 'credenciamentos') return
    const ultima = Math.max(0, Math.ceil(resposta.total / resposta.tamanho) - 1)
    if (resposta.pagina > ultima) {
      await navegar(aplicados.value, ultima)
      return
    }
    dados.value = resposta
  } catch (falha) {
    if (consulta === consultaAtual) {
      erro.value =
        falha instanceof ErroApi ? falha.message : 'Não foi possível listar os credenciamentos.'
    }
  } finally {
    if (consulta === consultaAtual) carregando.value = false
  }
}

async function navegar(consulta: FiltrosCredenciamento, pagina = 0) {
  const destino = {
    name: 'credenciamentos',
    query: {
      nome: consulta.nome.trim() || undefined,
      telefone: consulta.telefone.trim() || undefined,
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
    if (rota.name !== 'credenciamentos') return
    Object.assign(filtros, aplicados.value)
    void carregar()
  },
  { immediate: true },
)

async function excluir() {
  const registro = registroParaExcluir.value
  if (!registro || operando.value) return
  operando.value = true
  erro.value = ''
  try {
    await api.excluir(registro.id, registro.versao)
    registroParaExcluir.value = undefined
    aviso.value = 'Credenciamento excluído.'
    await carregar()
  } catch (falha) {
    erro.value =
      falha instanceof ErroApi ? falha.message : 'Não foi possível excluir o credenciamento.'
  } finally {
    operando.value = false
  }
}

async function submeter() {
  const registro = registroParaSubmeter.value
  if (!registro || operando.value) return
  operando.value = true
  erro.value = ''
  try {
    const estado = registro.recebedor
    const resultado = await api.submeter(
      registro.id,
      estado.ambiente,
      registro.versao,
      estado.podeReenviar ? (estado.tentativa ?? undefined) : undefined,
    )
    registroParaSubmeter.value = undefined
    aviso.value = resultado.orientacao ?? traduzirEnum('situacaoRecebedor', resultado.situacao)
    await carregar()
  } catch (falha) {
    erro.value = falha instanceof ErroApi ? falha.message : 'Não foi possível submeter à Stone.'
  } finally {
    operando.value = false
  }
}

function estadoStone(registro: CredenciamentoResumo) {
  return registro.recebedor.statusProvedor
    ? traduzirEnum('statusPagarme', registro.recebedor.statusProvedor)
    : traduzirEnum('situacaoRecebedor', registro.recebedor.situacao)
}
</script>

<template>
  <CabecalhoPagina
    titulo="Credenciamento"
    descricao="Pesquise e gerencie os credenciamentos enviados para análise."
  />

  <form class="filtros" aria-label="Pesquisar credenciamentos" @submit.prevent="navegar(filtros)">
    <div class="filtros__campos">
      <CampoTexto
        id="filtro-credenciamento-nome"
        v-model="filtros.nome"
        rotulo="Nome do cliente"
        maxlength="160"
        placeholder="Buscar pelo nome"
      />
      <CampoTexto
        id="filtro-credenciamento-telefone"
        v-model="filtros.telefone"
        rotulo="Telefone"
        maxlength="24"
        placeholder="Buscar pelo telefone"
      />
    </div>
    <div class="filtros__acoes">
      <BotaoBase variante="discreto" @click="navegar({ nome: '', telefone: '' })"
        >Limpar filtros</BotaoBase
      >
      <BotaoBase tipo="submit"><IconeBase nome="buscar" :tamanho="18" /> Pesquisar</BotaoBase>
    </div>
  </form>

  <p v-if="aviso" class="aviso" role="status">{{ aviso }}</p>
  <p v-if="erro" class="erro" role="alert">{{ erro }}</p>
  <section class="resultados" aria-labelledby="credenciamentos-resultados" :aria-busy="carregando">
    <div class="resultados__cabecalho">
      <h2 id="credenciamentos-resultados">Resultados</h2>
      <span v-if="!carregando && dados">{{ dados.total }} credenciamentos</span>
    </div>
    <p v-if="carregando" class="estado" role="status">Carregando credenciamentos…</p>
    <div v-else-if="erro && !dados" class="estado">
      <BotaoBase variante="discreto" @click="carregar">Tentar novamente</BotaoBase>
    </div>
    <p v-else-if="!dados?.itens.length" class="estado">Nenhum credenciamento encontrado.</p>
    <template v-else>
      <div class="tabela-rolavel">
        <table>
          <caption class="somente-leitor">
            Credenciamentos encontrados
          </caption>
          <thead>
            <tr>
              <th scope="col">Cliente</th>
              <th scope="col">Telefone</th>
              <th scope="col">Modalidade</th>
              <th scope="col">Completude</th>
              <th scope="col">Stone</th>
              <th scope="col">Atualizado</th>
              <th scope="col">Ações</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="registro in dados.itens" :key="registro.id">
              <th scope="row" data-rotulo="Cliente">
                {{ registro.nomeCliente || 'Nome não informado' }}
              </th>
              <td data-rotulo="Telefone">{{ registro.telefone || 'Não informado' }}</td>
              <td data-rotulo="Modalidade">
                {{
                  registro.modalidade
                    ? traduzirEnum('modalidadeCredenciamento', registro.modalidade)
                    : 'Não definida'
                }}
              </td>
              <td data-rotulo="Completude">{{ registro.completude.apto ? 'Apto' : 'Pendente' }}</td>
              <td data-rotulo="Stone">{{ estadoStone(registro) }}</td>
              <td data-rotulo="Atualizado">
                <time :datetime="registro.atualizadoEm">{{
                  dataFormatada.format(new Date(registro.atualizadoEm))
                }}</time>
              </td>
              <td data-rotulo="Ações">
                <div class="acoes">
                  <RouterLink
                    class="acao"
                    :to="{
                      name: 'credenciamentos-editar',
                      params: { id: registro.id },
                      query: rota.query,
                    }"
                    :aria-label="'Editar credenciamento de ' + (registro.nomeCliente || 'cliente')"
                    title="Editar"
                  >
                    <IconeBase nome="editar" :tamanho="17" />
                  </RouterLink>
                  <button
                    v-if="registro.modalidade === 'INDIVIDUAL' && registro.recebedor.podeEnviar"
                    type="button"
                    class="acao"
                    :disabled="operando"
                    :aria-label="'Submeter à Stone para ' + (registro.nomeCliente || 'cliente')"
                    title="Submeter à Stone"
                    @click="registroParaSubmeter = registro"
                  >
                    <IconeBase nome="seta" :tamanho="17" />
                  </button>
                  <button
                    type="button"
                    class="acao acao--excluir"
                    :disabled="operando"
                    :aria-label="'Excluir credenciamento de ' + (registro.nomeCliente || 'cliente')"
                    title="Excluir"
                    @click="registroParaExcluir = registro"
                  >
                    <IconeBase nome="lixeira" :tamanho="17" />
                  </button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <nav v-if="paginas > 1" class="paginacao" aria-label="Paginação de credenciamentos">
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
    v-if="registroParaExcluir"
    titulo="Excluir credenciamento"
    :ocupado="operando"
    @fechar="registroParaExcluir = undefined"
  >
    <p>
      Excluir o credenciamento de <strong>{{ registroParaExcluir.nomeCliente || 'cliente' }}</strong
      >?
    </p>
    <p
      v-if="
        registroParaExcluir.recebedor.envioAceito || registroParaExcluir.recebedor.emProcessamento
      "
    >
      O histórico da integração será preservado e os dados editáveis serão removidos.
    </p>
    <div class="filtros__acoes">
      <BotaoBase
        variante="discreto"
        :desabilitado="operando"
        @click="registroParaExcluir = undefined"
        >Cancelar</BotaoBase
      >
      <BotaoBase variante="perigo" :carregando="operando" @click="excluir"
        >Excluir credenciamento</BotaoBase
      >
    </div>
  </DialogoBase>

  <DialogoBase
    v-if="registroParaSubmeter"
    titulo="Submeter à Stone"
    :ocupado="operando"
    @fechar="registroParaSubmeter = undefined"
  >
    <p>
      Enviar os dados salvos de
      <strong>{{ registroParaSubmeter.nomeCliente || 'cliente' }}</strong> para análise?
    </p>
    <p>
      Ambiente:
      <strong>{{ traduzirEnum('ambienteStone', registroParaSubmeter.recebedor.ambiente) }}</strong
      >.
    </p>
    <p>A submissão chamará a conta Stone configurada para este ambiente.</p>
    <div class="filtros__acoes">
      <BotaoBase
        variante="discreto"
        :desabilitado="operando"
        @click="registroParaSubmeter = undefined"
        >Cancelar</BotaoBase
      >
      <BotaoBase :carregando="operando" @click="submeter">Confirmar submissão</BotaoBase>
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
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 14rem), 1fr));
  gap: var(--espaco-4);
}
.filtros__acoes,
.acoes {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: var(--espaco-3);
}
.filtros__acoes {
  justify-content: flex-end;
  margin-top: var(--espaco-4);
}
.aviso,
.erro {
  margin-bottom: var(--espaco-4);
  padding: var(--espaco-3) var(--espaco-4);
  border-radius: var(--raio-sm);
}
.aviso {
  color: var(--cor-sucesso);
  background: var(--cor-primaria-suave);
}
.erro {
  color: var(--cor-erro);
  background: var(--cor-erro-fundo);
}
.resultados {
  overflow: hidden;
}
.resultados__cabecalho {
  display: flex;
  justify-content: space-between;
  gap: var(--espaco-4);
  padding: var(--espaco-5);
}
.resultados__cabecalho h2 {
  font-size: var(--fonte-lg);
}
.estado {
  padding: var(--espaco-6);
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
  padding: var(--espaco-3) var(--espaco-4);
  border-top: var(--borda-fina) solid var(--cor-borda);
  vertical-align: middle;
}
th {
  font-size: var(--fonte-sm);
}
td {
  font-size: var(--fonte-sm);
}
.acao {
  display: grid;
  place-items: center;
  width: 2.35rem;
  height: 2.35rem;
  border: 0;
  border-radius: var(--raio-sm);
  color: var(--cor-texto-secundario);
  background: transparent;
}
.acao:hover:not(:disabled) {
  background: var(--cor-primaria-suave);
  color: var(--cor-primaria-texto);
}
.acao--excluir:hover:not(:disabled) {
  color: var(--cor-erro);
  background: var(--cor-erro-fundo);
}
.acao:disabled {
  opacity: 0.5;
}
.paginacao {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: var(--espaco-4);
  padding: var(--espaco-4) var(--espaco-5);
  border-top: var(--borda-fina) solid var(--cor-borda);
}
.somente-leitor {
  position: absolute;
  width: 1px;
  height: 1px;
  overflow: hidden;
  clip: rect(0, 0, 0, 0);
  white-space: nowrap;
}
@media (max-width: 48rem) {
  .tabela-rolavel {
    overflow: visible;
  }
  table,
  tbody,
  tr,
  th,
  td {
    display: block;
    width: 100%;
  }
  thead {
    position: absolute;
    width: 1px;
    height: 1px;
    overflow: hidden;
    clip: rect(0, 0, 0, 0);
  }
  tbody tr {
    padding: var(--espaco-3) 0;
    border-top: var(--borda-fina) solid var(--cor-borda);
  }
  th,
  td {
    display: flex;
    justify-content: space-between;
    gap: var(--espaco-4);
    padding: var(--espaco-2) var(--espaco-5);
    border: 0;
    text-align: right;
  }
  td::before {
    content: attr(data-rotulo);
    color: var(--cor-texto-secundario);
    font-weight: var(--peso-medio);
    text-align: left;
  }
  .paginacao {
    flex-wrap: wrap;
  }
}
</style>
