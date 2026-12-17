<script setup lang="ts">
import { useRoute } from 'vue-router'
import BotaoBase from '@/components/ui/BotaoBase.vue'
import CabecalhoPagina from '@/components/ui/CabecalhoPagina.vue'
import CampoSelecao from '@/components/ui/CampoSelecao.vue'
import CampoTexto from '@/components/ui/CampoTexto.vue'
import IconeBase from '@/components/ui/IconeBase.vue'
import { opcoesEnum, traduzirEnum } from '@/shared/traducoes/enums'
import { usePesquisaOportunidades } from '../composables/usePesquisaOportunidades'
import type { FiltrosOportunidades } from '../contratosOportunidades'
import { formatarDataHora, formatarMoeda } from '../formatoOportunidades'

const rota = useRoute()
const {
  filtros,
  dados,
  carregando,
  erro,
  erroFormulario,
  paginas,
  paginaAtual,
  carregar,
  pesquisar,
  limpar,
  mudarPagina,
} = usePesquisaOportunidades()

const opcoesTipoServico: { valor: FiltrosOportunidades['tipoServico']; texto: string }[] = [
  { valor: '', texto: 'Todos os tipos' },
  ...opcoesEnum('tipoServicoContratado'),
]
const opcoesSituacao: { valor: FiltrosOportunidades['situacaoExecucao']; texto: string }[] = [
  { valor: '', texto: 'Todas as situações' },
  ...opcoesEnum('situacaoExecucaoServico'),
]
const opcoesModalidade: { valor: FiltrosOportunidades['modalidade']; texto: string }[] = [
  { valor: '', texto: 'Todas as modalidades' },
  ...opcoesEnum('modalidadeJornada'),
]

function nomeEmpresa(oportunidade: {
  empresa: { nome: string | null; login: string; email: string }
}) {
  return oportunidade.empresa.nome || oportunidade.empresa.login
}

function resumoModalidades(modalidades: string[]) {
  return modalidades.map((modalidade) => traduzirEnum('modalidadeJornada', modalidade)).join(', ')
}
</script>

<template>
  <CabecalhoPagina
    titulo="Oportunidades de trabalho"
    descricao="Pesquise as contratações de divulgação e as oportunidades de trabalho registradas."
  />

  <form
    class="filtros"
    aria-label="Pesquisar oportunidades de trabalho"
    @submit.prevent="pesquisar"
  >
    <div class="filtros__campos">
      <CampoTexto
        id="oportunidade-filtro-empresa"
        v-model="filtros.empresa"
        rotulo="Empresa"
        maxlength="160"
        placeholder="Nome, login ou e-mail"
      />
      <CampoTexto
        id="oportunidade-filtro-vaga"
        v-model="filtros.vaga"
        rotulo="Vaga"
        maxlength="160"
        placeholder="Rótulo da vaga"
      />
      <CampoSelecao
        id="oportunidade-filtro-tipo-servico"
        v-model="filtros.tipoServico"
        rotulo="Tipo de serviço"
        :opcoes="opcoesTipoServico"
      />
      <CampoSelecao
        id="oportunidade-filtro-situacao"
        v-model="filtros.situacaoExecucao"
        rotulo="Situação de execução"
        :opcoes="opcoesSituacao"
      />
      <CampoSelecao
        id="oportunidade-filtro-modalidade"
        v-model="filtros.modalidade"
        rotulo="Modalidade da jornada"
        :opcoes="opcoesModalidade"
      />
      <CampoTexto
        id="oportunidade-filtro-criado-de"
        v-model="filtros.criadoDe"
        tipo="date"
        rotulo="Criada a partir de"
      />
      <CampoTexto
        id="oportunidade-filtro-criado-ate"
        v-model="filtros.criadoAte"
        tipo="date"
        rotulo="Criada até"
      />
    </div>
    <p v-if="erroFormulario" class="erro" role="alert">{{ erroFormulario }}</p>
    <div class="filtros__acoes">
      <BotaoBase variante="discreto" @click="limpar">Limpar filtros</BotaoBase>
      <BotaoBase tipo="submit"><IconeBase nome="buscar" :tamanho="18" /> Pesquisar</BotaoBase>
    </div>
  </form>

  <section class="resultados" aria-labelledby="oportunidades-resultados" :aria-busy="carregando">
    <div class="resultados__cabecalho">
      <h2 id="oportunidades-resultados">Resultados</h2>
      <span v-if="!carregando && !erro && dados"
        >{{ dados.total }} {{ dados.total === 1 ? 'oportunidade' : 'oportunidades' }}</span
      >
    </div>
    <p v-if="carregando" class="resultados__estado" role="status">
      Carregando oportunidades de trabalho…
    </p>
    <div v-else-if="erro" class="resultados__estado">
      <p role="alert">{{ erro }}</p>
      <BotaoBase variante="discreto" @click="carregar">Tentar novamente</BotaoBase>
    </div>
    <p v-else-if="!dados?.itens.length" class="resultados__estado">
      Nenhuma oportunidade de trabalho encontrada.
    </p>
    <template v-else>
      <div class="tabela-rolavel">
        <table>
          <caption class="somente-leitor">
            Oportunidades de trabalho encontradas
          </caption>
          <thead>
            <tr>
              <th scope="col">Data da contratação</th>
              <th scope="col">Empresa</th>
              <th scope="col">Vagas</th>
              <th scope="col">Resumo da jornada</th>
              <th scope="col">Resumo dos serviços</th>
              <th scope="col">Valor total</th>
              <th scope="col">Situação de execução</th>
              <th scope="col">Ações</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="oportunidade in dados.itens" :key="oportunidade.id">
              <td data-rotulo="Data da contratação">
                <time :datetime="oportunidade.criadoEm">{{
                  formatarDataHora(oportunidade.criadoEm)
                }}</time>
              </td>
              <th scope="row" data-rotulo="Empresa">
                <span class="empresa__nome">{{ nomeEmpresa(oportunidade) }}</span>
                <span class="empresa__detalhe">{{ oportunidade.empresa.login }}</span>
                <span class="empresa__detalhe">{{ oportunidade.empresa.email }}</span>
              </th>
              <td data-rotulo="Vagas">
                {{ oportunidade.vagas.length ? oportunidade.vagas.join(', ') : 'Nenhuma vaga' }}
              </td>
              <td data-rotulo="Resumo da jornada">
                <span
                  >{{ oportunidade.quantidadeJornadas }}
                  {{ oportunidade.quantidadeJornadas === 1 ? 'jornada' : 'jornadas' }}</span
                >
                <small v-if="oportunidade.modalidadesJornada.length">{{
                  resumoModalidades(oportunidade.modalidadesJornada)
                }}</small>
              </td>
              <td data-rotulo="Resumo dos serviços">
                <span>{{ oportunidade.quantidadePush }} push</span>
                <small
                  >{{ oportunidade.quantidadeBanner }}
                  {{ oportunidade.quantidadeBanner === 1 ? 'banner' : 'banners' }}</small
                >
              </td>
              <td data-rotulo="Valor total">
                {{ formatarMoeda(oportunidade.valorTotalCentavos) }}
              </td>
              <td data-rotulo="Situação de execução">
                {{ traduzirEnum('situacaoExecucaoAgregada', oportunidade.situacaoExecucao) }}
              </td>
              <td data-rotulo="Ações">
                <RouterLink
                  class="acao"
                  :to="{
                    name: 'marketing-oportunidade-detalhe',
                    params: { id: oportunidade.id },
                    query: rota.query,
                  }"
                  :aria-label="'Detalhar oportunidade de ' + nomeEmpresa(oportunidade)"
                  >Detalhar</RouterLink
                >
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <nav v-if="paginas > 1" class="paginacao" aria-label="Paginação de oportunidades">
        <span>Página {{ paginaAtual + 1 }} de {{ paginas }}</span>
        <div class="acoes">
          <BotaoBase
            variante="discreto"
            :desabilitado="paginaAtual === 0"
            @click="mudarPagina(paginaAtual - 1)"
            >Anterior</BotaoBase
          >
          <BotaoBase
            variante="discreto"
            :desabilitado="paginaAtual + 1 >= paginas"
            @click="mudarPagina(paginaAtual + 1)"
            >Próxima</BotaoBase
          >
        </div>
      </nav>
    </template>
  </section>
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
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 12rem), 1fr));
  gap: var(--espaco-4);
}
.filtros__acoes,
.acoes {
  display: flex;
  flex-wrap: wrap;
  gap: var(--espaco-3);
}
.filtros__acoes {
  margin-top: var(--espaco-4);
  justify-content: flex-end;
}
.erro {
  margin-top: var(--espaco-4);
  padding: var(--espaco-3) var(--espaco-4);
  border-radius: var(--raio-sm);
  color: var(--cor-erro);
  background: var(--cor-erro-fundo);
}
.resultados {
  overflow: hidden;
}
.resultados__cabecalho,
.paginacao {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: var(--espaco-3);
  padding: var(--espaco-4) var(--espaco-5);
}
.resultados__cabecalho h2 {
  font-size: var(--fonte-lg);
}
.resultados__cabecalho span,
.paginacao span,
.resultados__estado {
  color: var(--cor-texto-secundario);
  font-size: var(--fonte-sm);
}
.resultados__estado {
  display: grid;
  justify-items: center;
  gap: var(--espaco-4);
  padding: var(--espaco-12) var(--espaco-5);
  text-align: center;
}
.tabela-rolavel {
  overflow-x: auto;
}
table {
  width: 100%;
  min-width: 72rem;
  border-collapse: collapse;
  text-align: left;
  font-size: var(--fonte-sm);
}
th,
td {
  padding: var(--espaco-3) var(--espaco-4);
  border-top: var(--borda-fina) solid var(--cor-borda);
  vertical-align: top;
  overflow-wrap: anywhere;
}
thead {
  background: var(--cor-fundo);
  color: var(--cor-texto-secundario);
}
thead th {
  font-size: var(--fonte-xs);
  font-weight: var(--peso-forte);
  white-space: nowrap;
}
tbody th {
  font-weight: var(--peso-medio);
}
.empresa__nome,
.empresa__detalhe,
td small {
  display: block;
}
.empresa__detalhe,
td small {
  margin-top: var(--espaco-1);
  color: var(--cor-texto-secundario);
  font-size: var(--fonte-xs);
}
.acao {
  display: inline-flex;
  align-items: center;
  min-height: 2.25rem;
  padding: 0 var(--espaco-3);
  border: var(--borda-fina) solid var(--cor-borda);
  border-radius: var(--raio-sm);
  color: var(--cor-primaria-texto);
  font-weight: var(--peso-forte);
  white-space: nowrap;
}
.acao:hover {
  background: var(--cor-primaria-suave);
}
.paginacao {
  border-top: var(--borda-fina) solid var(--cor-borda);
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
</style>
