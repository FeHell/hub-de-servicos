<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import BotaoBase from '@/components/ui/BotaoBase.vue'
import CabecalhoPagina from '@/components/ui/CabecalhoPagina.vue'
import DialogoBase from '@/components/ui/DialogoBase.vue'
import { ErroApi } from '@/services/clienteHttp'
import { traduzirEnum } from '@/shared/traducoes/enums'
import type { OportunidadeDetalhe } from '../contratosOportunidades'
import {
  duracaoBanner,
  formatarCoordenada,
  formatarDataHora,
  formatarDataIso,
  formatarHora,
  formatarMoeda,
  formatarTextoOuTraco,
} from '../formatoOportunidades'
import { useOportunidadesApi } from '../services/oportunidadesApi'

const rota = useRoute()
const router = useRouter()
const api = useOportunidadesApi()
const oportunidade = ref<OportunidadeDetalhe>()
const carregando = ref(true)
const erro = ref('')
const dialogoEstornoAberto = ref(false)
const estornando = ref(false)
const erroEstorno = ref('')
const falhaBanner = computed(() =>
  oportunidade.value?.servicos.find(
    (s) =>
      s.tipoServico === 'BANNER' &&
      s.situacaoExecucao === 'FALHA' &&
      s.situacaoPagamento === 'PAGO',
  ),
)
const confirmarBanner = ref(false)
const reprocessando = ref(false)
const erroBanner = ref('')
const avisoBanner = ref('')

async function reprocessarBanner() {
  if (!falhaBanner.value || reprocessando.value || estornando.value) return
  const id = idDaRota()
  reprocessando.value = true
  erroBanner.value = ''
  try {
    await api.reprocessarBanner(id)
    if (id !== idDaRota()) return
    await carregar()
    if (id === idDaRota())
      avisoBanner.value = 'Banner reenviado à fila de geração. O pagamento foi mantido.'
  } catch (falha) {
    if (id === idDaRota())
      erroBanner.value =
        falha instanceof ErroApi ? falha.message : 'Não foi possível reagendar o banner.'
  } finally {
    reprocessando.value = false
  }
}

function idDaRota() {
  return typeof rota.params.id === 'string' ? rota.params.id : ''
}

async function carregar() {
  const id = idDaRota()
  if (!id) {
    erro.value = 'Oportunidade de trabalho não encontrada.'
    carregando.value = false
    return
  }
  carregando.value = true
  confirmarBanner.value = false
  erroBanner.value = ''
  avisoBanner.value = ''
  erro.value = ''
  dialogoEstornoAberto.value = false
  erroEstorno.value = ''
  try {
    const resposta = await api.consultar(id)
    if (resposta.id !== idDaRota()) return
    oportunidade.value = resposta
  } catch (falha) {
    if (id === idDaRota()) {
      erro.value =
        falha instanceof ErroApi ? falha.message : 'Não foi possível carregar a oportunidade.'
    }
  } finally {
    if (id === idDaRota()) carregando.value = false
  }
}

watch(() => rota.params.id, carregar)
onMounted(carregar)

function voltar() {
  void router.push({ name: 'marketing-oportunidades', query: rota.query })
}

function abrirEstorno() {
  erroEstorno.value = ''
  dialogoEstornoAberto.value = true
}

function fecharEstorno() {
  if (estornando.value) return
  dialogoEstornoAberto.value = false
}

async function confirmarEstorno() {
  if (estornando.value || !oportunidade.value) return
  estornando.value = true
  erroEstorno.value = ''
  try {
    oportunidade.value = await api.estornar(oportunidade.value.id)
    dialogoEstornoAberto.value = false
  } catch (falha) {
    erroEstorno.value =
      falha instanceof ErroApi ? falha.message : 'Não foi possível estornar o pagamento.'
  } finally {
    estornando.value = false
  }
}
</script>

<template>
  <CabecalhoPagina
    titulo="Detalhe da oportunidade"
    descricao="Dados persistidos da contratação, da jornada e dos serviços contratados."
  >
    <BotaoBase variante="discreto" @click="voltar">Voltar para a pesquisa</BotaoBase>
  </CabecalhoPagina>

  <p v-if="carregando" class="estado" role="status">Carregando oportunidade de trabalho…</p>
  <div v-else-if="erro" class="estado">
    <p role="alert">{{ erro }}</p>
    <BotaoBase variante="discreto" @click="carregar">Tentar novamente</BotaoBase>
  </div>

  <div v-else-if="oportunidade" class="detalhe">
    <section class="bloco" aria-labelledby="titulo-oportunidade">
      <h2 id="titulo-oportunidade">Oportunidade</h2>
      <dl class="dados">
        <div>
          <dt>Identificador</dt>
          <dd>{{ oportunidade.id }}</dd>
        </div>
        <div>
          <dt>Criada em</dt>
          <dd>
            <time :datetime="oportunidade.criadoEm">{{
              formatarDataHora(oportunidade.criadoEm)
            }}</time>
          </dd>
        </div>
        <div>
          <dt>Atualizada em</dt>
          <dd>
            <time :datetime="oportunidade.atualizadoEm">{{
              formatarDataHora(oportunidade.atualizadoEm)
            }}</time>
          </dd>
        </div>
      </dl>

      <h3>Empresa</h3>
      <dl class="dados">
        <div>
          <dt>Nome</dt>
          <dd>{{ formatarTextoOuTraco(oportunidade.empresa.nome) }}</dd>
        </div>
        <div>
          <dt>Login</dt>
          <dd>{{ oportunidade.empresa.login }}</dd>
        </div>
        <div>
          <dt>E-mail</dt>
          <dd>{{ oportunidade.empresa.email }}</dd>
        </div>
        <div>
          <dt>Telefone</dt>
          <dd>{{ formatarTextoOuTraco(oportunidade.empresa.telefone) }}</dd>
        </div>
      </dl>

      <h3>Aplicação</h3>
      <dl class="dados">
        <div>
          <dt>Nome</dt>
          <dd>{{ oportunidade.aplicacao.nome }}</dd>
        </div>
        <div>
          <dt>Slug</dt>
          <dd>{{ oportunidade.aplicacao.slug }}</dd>
        </div>
        <div>
          <dt>Identificador</dt>
          <dd>{{ oportunidade.aplicacao.id }}</dd>
        </div>
      </dl>
    </section>

    <section class="bloco" aria-labelledby="titulo-vagas">
      <h2 id="titulo-vagas">Vagas</h2>
      <ul v-if="oportunidade.vagas.length" class="lista-vagas">
        <li v-for="vaga in oportunidade.vagas" :key="vaga.rotulo">
          <span>{{ vaga.rotulo }}</span>
          <small>{{ vaga.personalizada ? 'Personalizada' : 'Catálogo' }}</small>
        </li>
      </ul>
      <p v-else class="sem-dados">Nenhuma vaga informada.</p>

      <h3>Localização da vaga</h3>
      <dl v-if="oportunidade.localizacao" class="dados">
        <div>
          <dt>Rótulo</dt>
          <dd>{{ formatarTextoOuTraco(oportunidade.localizacao.rotulo) }}</dd>
        </div>
        <div>
          <dt>Latitude</dt>
          <dd>{{ formatarCoordenada(oportunidade.localizacao.latitude) }}</dd>
        </div>
        <div>
          <dt>Longitude</dt>
          <dd>{{ formatarCoordenada(oportunidade.localizacao.longitude) }}</dd>
        </div>
      </dl>
      <p v-else class="sem-dados">Localização não registrada.</p>
    </section>

    <section class="bloco" aria-labelledby="titulo-jornadas">
      <h2 id="titulo-jornadas">Jornadas</h2>
      <div class="tabela-rolavel">
        <table>
          <caption class="somente-leitor">
            Jornadas de trabalho da oportunidade
          </caption>
          <thead>
            <tr>
              <th scope="col">Modalidade</th>
              <th scope="col">Data inicial</th>
              <th scope="col">Data final</th>
              <th scope="col">Horário inicial</th>
              <th scope="col">Horário final</th>
              <th scope="col">Criada em</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="jornada in oportunidade.jornadas" :key="jornada.id">
              <td data-rotulo="Modalidade">
                {{ traduzirEnum('modalidadeJornada', jornada.modalidade) }}
              </td>
              <td data-rotulo="Data inicial">{{ formatarDataIso(jornada.dataInicio) }}</td>
              <td data-rotulo="Data final">{{ formatarDataIso(jornada.dataFim) }}</td>
              <td data-rotulo="Horário inicial">{{ formatarHora(jornada.horaInicio) }}</td>
              <td data-rotulo="Horário final">{{ formatarHora(jornada.horaFim) }}</td>
              <td data-rotulo="Criada em">
                <time :datetime="jornada.criadoEm">{{ formatarDataHora(jornada.criadoEm) }}</time>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>

    <section class="bloco" aria-labelledby="titulo-servicos">
      <h2 id="titulo-servicos">Serviços contratados</h2>
      <p>
        Agendamentos no horário de Brasília. Cada linha de banner corresponde a um período
        contratado.
      </p>
      <p v-if="avisoBanner" role="status">{{ avisoBanner }}</p>
      <div v-if="falhaBanner && oportunidade.pagamento.status === 'PAGO'">
        <p>
          Falha ao gerar o banner <code>{{ falhaBanner.motivoExecucao }}</code>
        </p>
        <BotaoBase variante="discreto" :desabilitado="estornando" @click="confirmarBanner = true">
          Reprocessar banner
        </BotaoBase>
      </div>
      <div class="tabela-rolavel">
        <table>
          <caption class="somente-leitor">
            Serviços contratados na oportunidade
          </caption>
          <thead>
            <tr>
              <th scope="col">Tipo</th>
              <th scope="col">Sequência</th>
              <th scope="col">Início do agendamento</th>
              <th scope="col">Fim do agendamento</th>
              <th scope="col">Valor</th>
              <th scope="col">Situação do pagamento</th>
              <th scope="col">Situação da execução</th>
              <th scope="col">Criado em</th>
              <th scope="col">Atualizado em</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="servico in oportunidade.servicos" :key="servico.id">
              <td data-rotulo="Tipo">
                {{ traduzirEnum('tipoServicoContratado', servico.tipoServico) }}
              </td>
              <td data-rotulo="Sequência">{{ servico.sequencia }}</td>
              <td data-rotulo="Início do agendamento">
                <time v-if="servico.inicioEm" :datetime="servico.inicioEm">{{
                  formatarDataHora(servico.inicioEm)
                }}</time>
                <span v-else>—</span>
              </td>
              <td data-rotulo="Fim do agendamento">
                <time v-if="servico.fimEm" :datetime="servico.fimEm">{{
                  formatarDataHora(servico.fimEm)
                }}</time>
                <span v-else>—</span>
                <div v-if="servico.tipoServico === 'BANNER' && servico.inicioEm && servico.fimEm">
                  <strong>{{ duracaoBanner(servico.inicioEm, servico.fimEm) }}</strong>
                </div>
              </td>
              <td data-rotulo="Valor">{{ formatarMoeda(servico.valorCentavos) }}</td>
              <td data-rotulo="Situação do pagamento">
                {{ traduzirEnum('situacaoPagamentoServico', servico.situacaoPagamento) }}
              </td>
              <td data-rotulo="Situação da execução">
                {{ traduzirEnum('situacaoExecucaoServico', servico.situacaoExecucao) }}
              </td>
              <td data-rotulo="Criado em">
                <time :datetime="servico.criadoEm">{{ formatarDataHora(servico.criadoEm) }}</time>
              </td>
              <td data-rotulo="Atualizado em">
                <time :datetime="servico.atualizadoEm">{{
                  formatarDataHora(servico.atualizadoEm)
                }}</time>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>

    <section class="bloco" aria-labelledby="titulo-pagamento">
      <h2 id="titulo-pagamento">Pagamento</h2>
      <dl class="dados">
        <div>
          <dt>Forma</dt>
          <dd>{{ traduzirEnum('formaPagamento', oportunidade.pagamento.forma) }}</dd>
        </div>
        <div>
          <dt>Identificador</dt>
          <dd>{{ oportunidade.pagamento.id }}</dd>
        </div>
        <div>
          <dt>Ambiente</dt>
          <dd>{{ oportunidade.pagamento.ambiente }}</dd>
        </div>
        <div>
          <dt>Status</dt>
          <dd>{{ traduzirEnum('statusPagamentoAnuncio', oportunidade.pagamento.status) }}</dd>
        </div>
        <div>
          <dt>Valor total</dt>
          <dd>{{ formatarMoeda(oportunidade.pagamento.valorCentavos) }}</dd>
        </div>
        <div>
          <dt>Preço unitário de push</dt>
          <dd>{{ formatarMoeda(oportunidade.pagamento.precoPushCentavos) }}</dd>
        </div>
        <div>
          <dt>Preço unitário de banner</dt>
          <dd>{{ formatarMoeda(oportunidade.pagamento.precoBannerCentavos) }}</dd>
        </div>
        <div>
          <dt>Recebedor da plataforma</dt>
          <dd>{{ formatarTextoOuTraco(oportunidade.pagamento.idRecebedorPlataforma) }}</dd>
        </div>
        <div>
          <dt>Mensagem</dt>
          <dd>{{ formatarTextoOuTraco(oportunidade.pagamento.mensagem) }}</dd>
        </div>
        <div>
          <dt>Criado em</dt>
          <dd>
            <time :datetime="oportunidade.pagamento.criadoEm">{{
              formatarDataHora(oportunidade.pagamento.criadoEm)
            }}</time>
          </dd>
        </div>
        <div>
          <dt>Atualizado em</dt>
          <dd>
            <time :datetime="oportunidade.pagamento.atualizadoEm">{{
              formatarDataHora(oportunidade.pagamento.atualizadoEm)
            }}</time>
          </dd>
        </div>
      </dl>

      <div v-if="oportunidade.pagamento.status === 'PAGO'" class="pagamento__acoes">
        <BotaoBase variante="perigo" aria-haspopup="dialog" @click="abrirEstorno">
          Estornar pagamento
        </BotaoBase>
      </div>

      <template v-if="oportunidade.pagamento.cartao">
        <h3>Dados do cartão</h3>
        <dl class="dados">
          <div>
            <dt>Customer</dt>
            <dd>{{ formatarTextoOuTraco(oportunidade.pagamento.cartao.idCustomerPagarme) }}</dd>
          </div>
          <div>
            <dt>Cartão</dt>
            <dd>{{ formatarTextoOuTraco(oportunidade.pagamento.cartao.idCartaoPagarme) }}</dd>
          </div>
          <div>
            <dt>Bandeira</dt>
            <dd>{{ formatarTextoOuTraco(oportunidade.pagamento.cartao.bandeira) }}</dd>
          </div>
          <div>
            <dt>Últimos quatro dígitos</dt>
            <dd>{{ formatarTextoOuTraco(oportunidade.pagamento.cartao.ultimosQuatro) }}</dd>
          </div>
          <div>
            <dt>Pedido no provedor</dt>
            <dd>{{ formatarTextoOuTraco(oportunidade.pagamento.cartao.idPedidoPagarme) }}</dd>
          </div>
          <div>
            <dt>Status no provedor</dt>
            <dd>
              {{ formatarTextoOuTraco(oportunidade.pagamento.cartao.statusPedidoPagarme) }}
            </dd>
          </div>
        </dl>
      </template>

      <template v-if="oportunidade.pagamento.pix">
        <h3>Dados do PIX</h3>
        <dl class="dados">
          <div>
            <dt>Pedido no provedor</dt>
            <dd>{{ formatarTextoOuTraco(oportunidade.pagamento.pix.idPedidoPagarme) }}</dd>
          </div>
          <div>
            <dt>Cobrança</dt>
            <dd>{{ formatarTextoOuTraco(oportunidade.pagamento.pix.idCobrancaPagarme) }}</dd>
          </div>
          <div>
            <dt>Transação</dt>
            <dd>{{ formatarTextoOuTraco(oportunidade.pagamento.pix.idTransacaoPagarme) }}</dd>
          </div>
          <div>
            <dt>End-to-end</dt>
            <dd>{{ formatarTextoOuTraco(oportunidade.pagamento.pix.endToEndId) }}</dd>
          </div>
          <div>
            <dt>Status do pedido no provedor</dt>
            <dd>{{ formatarTextoOuTraco(oportunidade.pagamento.pix.statusPedidoPagarme) }}</dd>
          </div>
          <div>
            <dt>Status da cobrança no provedor</dt>
            <dd>{{ formatarTextoOuTraco(oportunidade.pagamento.pix.statusCobrancaPagarme) }}</dd>
          </div>
          <div>
            <dt>Expira em</dt>
            <dd>
              <time
                v-if="oportunidade.pagamento.pix.expiraEm"
                :datetime="oportunidade.pagamento.pix.expiraEm"
                >{{ formatarDataHora(oportunidade.pagamento.pix.expiraEm) }}</time
              >
              <span v-else>—</span>
            </dd>
          </div>
          <div>
            <dt>Último evento</dt>
            <dd>{{ formatarTextoOuTraco(oportunidade.pagamento.pix.ultimoEventoId) }}</dd>
          </div>
        </dl>
        <details class="recolhivel">
          <summary>QR Code e código copia e cola do PIX</summary>
          <dl class="dados">
            <div>
              <dt>URL do QR Code</dt>
              <dd>{{ formatarTextoOuTraco(oportunidade.pagamento.pix.qrCodeUrl) }}</dd>
            </div>
            <div>
              <dt>Código copia e cola</dt>
              <dd>
                <code class="codigo-pix">{{
                  formatarTextoOuTraco(oportunidade.pagamento.pix.qrCode)
                }}</code>
              </dd>
            </div>
          </dl>
        </details>
      </template>
    </section>

    <DialogoBase
      v-if="confirmarBanner"
      titulo="Reprocessar banner"
      :ocupado="reprocessando"
      @fechar="confirmarBanner = false"
    >
      <p>
        Confira o histórico do HTML/CSS to Image antes de prosseguir. A nova tentativa pode consumir
        um crédito. O anunciante não será cobrado novamente.
      </p>
      <p v-if="erroBanner" role="alert" class="estorno__erro">{{ erroBanner }}</p>
      <div class="estorno__acoes">
        <BotaoBase
          variante="discreto"
          autofocus
          :desabilitado="reprocessando"
          @click="confirmarBanner = false"
          >Cancelar</BotaoBase
        >
        <BotaoBase :carregando="reprocessando" @click="reprocessarBanner"
          >Confirmar geração</BotaoBase
        >
      </div>
    </DialogoBase>
    <DialogoBase
      v-if="dialogoEstornoAberto"
      titulo="Estornar pagamento"
      :ocupado="estornando"
      @fechar="fecharEstorno"
    >
      <p class="estorno__texto">
        O pagamento de
        <strong>{{ formatarMoeda(oportunidade.pagamento.valorCentavos) }}</strong> via
        {{ traduzirEnum('formaPagamento', oportunidade.pagamento.forma) }} será estornado no
        provedor e esta oportunidade e seus serviços serão marcados como estornados. Esta ação não
        pode ser desfeita.
      </p>
      <p v-if="erroEstorno" class="estorno__erro" role="alert">{{ erroEstorno }}</p>
      <div class="estorno__acoes">
        <BotaoBase variante="discreto" autofocus :desabilitado="estornando" @click="fecharEstorno">
          Cancelar
        </BotaoBase>
        <BotaoBase variante="perigo" :carregando="estornando" @click="confirmarEstorno">
          {{ estornando ? 'Estornando…' : 'Confirmar estorno' }}
        </BotaoBase>
      </div>
    </DialogoBase>
  </div>
</template>

<style scoped>
.estado {
  display: grid;
  justify-items: center;
  gap: var(--espaco-4);
  padding: var(--espaco-12) var(--espaco-5);
  text-align: center;
  color: var(--cor-texto-secundario);
}
.detalhe {
  display: grid;
  gap: var(--espaco-6);
}
.bloco {
  padding: var(--espaco-5);
  background: var(--cor-superficie);
  border: var(--borda-fina) solid var(--cor-borda);
  border-radius: var(--raio-md);
  box-shadow: var(--sombra-card);
  overflow: hidden;
}
h2 {
  font-size: var(--fonte-lg);
}
h3 {
  margin-top: var(--espaco-6);
  font-size: var(--fonte-md);
}
.dados {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 16rem), 1fr));
  gap: var(--espaco-4);
  margin-top: var(--espaco-4);
}
.dados dt {
  color: var(--cor-texto-secundario);
  font-size: var(--fonte-xs);
}
.dados dd {
  margin-top: var(--espaco-1);
  overflow-wrap: anywhere;
}
.lista-vagas {
  display: flex;
  flex-wrap: wrap;
  gap: var(--espaco-2);
  margin-top: var(--espaco-4);
  padding: 0;
  list-style: none;
}
.lista-vagas li {
  display: flex;
  align-items: center;
  gap: var(--espaco-2);
  padding: var(--espaco-2) var(--espaco-3);
  border-radius: var(--raio-sm);
  background: var(--cor-fundo);
}
.lista-vagas small {
  color: var(--cor-texto-secundario);
}
.sem-dados {
  margin-top: var(--espaco-4);
  color: var(--cor-texto-secundario);
}
.tabela-rolavel {
  margin-top: var(--espaco-4);
  overflow-x: auto;
}
table {
  width: 100%;
  min-width: 48rem;
  border-collapse: collapse;
  text-align: left;
  font-size: var(--fonte-sm);
}
th,
td {
  padding: var(--espaco-3) var(--espaco-2);
  border-top: var(--borda-fina) solid var(--cor-borda);
  vertical-align: top;
  overflow-wrap: anywhere;
}
thead th {
  color: var(--cor-texto-secundario);
  font-size: var(--fonte-xs);
  font-weight: var(--peso-forte);
  white-space: nowrap;
}
.recolhivel {
  margin-top: var(--espaco-6);
  padding: var(--espaco-4);
  border: var(--borda-fina) solid var(--cor-borda);
  border-radius: var(--raio-sm);
}
.recolhivel summary {
  cursor: pointer;
  color: var(--cor-primaria-texto);
  font-weight: var(--peso-forte);
}
.codigo-pix {
  display: block;
  padding: var(--espaco-3);
  border-radius: var(--raio-sm);
  background: var(--cor-fundo);
  white-space: pre-wrap;
  word-break: break-all;
}
.pagamento__acoes {
  display: flex;
  justify-content: flex-end;
  margin-top: var(--espaco-6);
}
.estorno__texto {
  line-height: 1.6;
  overflow-wrap: anywhere;
}
.estorno__erro {
  color: var(--cor-erro);
  margin-top: var(--espaco-4);
}
.estorno__acoes {
  display: flex;
  justify-content: flex-end;
  flex-wrap: wrap;
  gap: var(--espaco-3);
  margin-top: var(--espaco-6);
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
