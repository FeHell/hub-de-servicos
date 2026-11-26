<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { onBeforeRouteLeave } from 'vue-router'
import { useRoute, useRouter } from 'vue-router'
import BotaoBase from '@/components/ui/BotaoBase.vue'
import CabecalhoPagina from '@/components/ui/CabecalhoPagina.vue'
import CampoSelecao from '@/components/ui/CampoSelecao.vue'
import CampoTexto from '@/components/ui/CampoTexto.vue'
import DialogoBase from '@/components/ui/DialogoBase.vue'
import { ErroApi } from '@/services/clienteHttp'
import { opcoesEnum, traduzirEnum } from '@/shared/traducoes/enums'
import type {
  AmbienteStone,
  ConfirmacaoAlteracao,
  Credenciamento,
  DadosCredenciamento,
  EnderecoCredenciamento,
  TipoContaBancaria,
  TipoTelefoneCredenciamento,
  TipoTitularConta,
} from '../contratos'
import { useCredenciamentosApi } from '../services/credenciamentosApi'

type CamposEndereco = { [Chave in keyof Required<EnderecoCredenciamento>]-?: string }
type CampoTextoForm<Objeto extends object> = {
  chave: { [Chave in keyof Objeto]: Objeto[Chave] extends string ? Chave : never }[keyof Objeto]
  rotulo: string
  maximo?: number
  tipo?: 'text' | 'email' | 'date' | 'tel'
}

interface FormularioCredenciamento {
  modalidade: 'INDIVIDUAL' | 'CORPORATION'
  pessoaFisica: {
    nome: string
    cpf: string
    email: string
    telefone: string
    tipoTelefone: string
    siteUrl: string
    nascimento: string
    profissao: string
    rendaMensal: string
    endereco: CamposEndereco
  }
  empresa: {
    razaoSocial: string
    nomeFantasia: string
    cnpj: string
    email: string
    telefone: string
    tipoTelefone: string
    faturamento: string
    faturamentoAnual: string
    siteUrl: string
    tipoSocietario: string
    dataFundacao: string
    endereco: CamposEndereco
  }
  representante: {
    nome: string
    cpf: string
    email: string
    telefone: string
    tipoTelefone: string
    nascimento: string
    profissao: string
    renda: string
    rendaMensal: string
    representanteLegal: string
    socioQsa: string
    endereco: CamposEndereco
  }
  contaBancaria: {
    titular: string
    documento: string
    tipoTitular: string
    tipo: string
    banco: string
    agencia: string
    digitoAgencia: string
    conta: string
    digitoConta: string
  }
}

const route = useRoute()
const router = useRouter()
const api = useCredenciamentosApi()
const id = computed(() => (typeof route.params.id === 'string' ? route.params.id : ''))
const credenciamento = ref<Credenciamento>()
const formulario = ref<FormularioCredenciamento>()
const original = ref('')
const carregando = ref(true)
const salvando = ref(false)
const submetendo = ref(false)
const erro = ref('')
const aviso = ref('')
const confirmacaoNecessaria = ref<boolean>()
const ambienteConfirmacao = ref<AmbienteStone>()
const dataFormatada = new Intl.DateTimeFormat('pt-BR')
let consultaAtual = 0

const modalidadeOpcoes = opcoesEnum('modalidadeCredenciamento')
const telefoneOpcoes = [
  { valor: '', texto: 'Selecione o tipo' },
  ...opcoesEnum('tipoTelefoneCredenciamento'),
]
const contaOpcoes = [{ valor: '', texto: 'Selecione o tipo' }, ...opcoesEnum('tipoContaBancaria')]
const titularOpcoes = [
  { valor: '', texto: 'Selecione o titular' },
  ...opcoesEnum('tipoTitularConta'),
]
const booleanOpcoes = [
  { valor: '', texto: 'Não informado' },
  { valor: 'true', texto: 'Sim' },
  { valor: 'false', texto: 'Não' },
]
const pessoaFisicaCampos: CampoTextoForm<
  Omit<FormularioCredenciamento['pessoaFisica'], 'endereco' | 'tipoTelefone'>
>[] = [
  { chave: 'nome', rotulo: 'Nome completo', maximo: 160 },
  { chave: 'cpf', rotulo: 'CPF', maximo: 16 },
  { chave: 'email', rotulo: 'E-mail', tipo: 'email', maximo: 254 },
  { chave: 'telefone', rotulo: 'Telefone', tipo: 'tel', maximo: 24 },
  { chave: 'siteUrl', rotulo: 'Site', maximo: 2048 },
  { chave: 'nascimento', rotulo: 'Data de nascimento', tipo: 'date' },
  { chave: 'profissao', rotulo: 'Profissão', maximo: 100 },
  { chave: 'rendaMensal', rotulo: 'Renda mensal', maximo: 30 },
]
const empresaCampos: CampoTextoForm<
  Omit<FormularioCredenciamento['empresa'], 'endereco' | 'tipoTelefone'>
>[] = [
  { chave: 'razaoSocial', rotulo: 'Razão social', maximo: 160 },
  { chave: 'nomeFantasia', rotulo: 'Nome fantasia', maximo: 160 },
  { chave: 'cnpj', rotulo: 'CNPJ', maximo: 18 },
  { chave: 'email', rotulo: 'E-mail', tipo: 'email', maximo: 254 },
  { chave: 'telefone', rotulo: 'Telefone', tipo: 'tel', maximo: 24 },
  { chave: 'faturamento', rotulo: 'Faturamento legado', maximo: 30 },
  { chave: 'faturamentoAnual', rotulo: 'Faturamento anual', maximo: 30 },
  { chave: 'siteUrl', rotulo: 'Site', maximo: 2048 },
  { chave: 'tipoSocietario', rotulo: 'Tipo societário', maximo: 100 },
  { chave: 'dataFundacao', rotulo: 'Data de fundação', tipo: 'date' },
]
const representanteCampos: CampoTextoForm<
  Omit<
    FormularioCredenciamento['representante'],
    'endereco' | 'tipoTelefone' | 'representanteLegal' | 'socioQsa'
  >
>[] = [
  { chave: 'nome', rotulo: 'Nome completo', maximo: 160 },
  { chave: 'cpf', rotulo: 'CPF', maximo: 16 },
  { chave: 'email', rotulo: 'E-mail', tipo: 'email', maximo: 254 },
  { chave: 'telefone', rotulo: 'Telefone', tipo: 'tel', maximo: 24 },
  { chave: 'nascimento', rotulo: 'Data de nascimento', tipo: 'date' },
  { chave: 'profissao', rotulo: 'Profissão', maximo: 100 },
  { chave: 'renda', rotulo: 'Renda legada', maximo: 30 },
  { chave: 'rendaMensal', rotulo: 'Renda mensal', maximo: 30 },
]
const enderecoCampos: CampoTextoForm<CamposEndereco>[] = [
  { chave: 'cep', rotulo: 'CEP', maximo: 10 },
  { chave: 'logradouro', rotulo: 'Logradouro', maximo: 160 },
  { chave: 'numero', rotulo: 'Número', maximo: 20 },
  { chave: 'complemento', rotulo: 'Complemento', maximo: 100 },
  { chave: 'bairro', rotulo: 'Bairro', maximo: 100 },
  { chave: 'cidade', rotulo: 'Cidade', maximo: 120 },
  { chave: 'uf', rotulo: 'UF', maximo: 2 },
  { chave: 'pontoReferencia', rotulo: 'Ponto de referência', maximo: 160 },
]
const contaCampos: CampoTextoForm<
  Omit<FormularioCredenciamento['contaBancaria'], 'tipo' | 'tipoTitular'>
>[] = [
  { chave: 'titular', rotulo: 'Titular da conta', maximo: 160 },
  { chave: 'documento', rotulo: 'Documento do titular', maximo: 18 },
  { chave: 'banco', rotulo: 'Banco', maximo: 100 },
  { chave: 'agencia', rotulo: 'Agência', maximo: 20 },
  { chave: 'digitoAgencia', rotulo: 'Dígito da agência', maximo: 4 },
  { chave: 'conta', rotulo: 'Conta', maximo: 30 },
  { chave: 'digitoConta', rotulo: 'Dígito da conta', maximo: 4 },
]

function texto(valor: unknown) {
  return valor === null || valor === undefined ? '' : String(valor)
}

function prepararEndereco(endereco?: EnderecoCredenciamento | null): CamposEndereco {
  return {
    cep: texto(endereco?.cep),
    logradouro: texto(endereco?.logradouro),
    numero: texto(endereco?.numero),
    complemento: texto(endereco?.complemento),
    bairro: texto(endereco?.bairro),
    cidade: texto(endereco?.cidade),
    uf: texto(endereco?.uf),
    pontoReferencia: texto(endereco?.pontoReferencia),
  }
}

function criarFormulario(dados?: DadosCredenciamento): FormularioCredenciamento {
  const pessoaFisica = dados?.pessoaFisica
  const empresa = dados?.empresa
  const representante = dados?.representante
  const conta = dados?.contaBancaria
  return {
    modalidade: dados?.modalidade === 'CORPORATION' ? 'CORPORATION' : 'INDIVIDUAL',
    pessoaFisica: {
      nome: texto(pessoaFisica?.nome),
      cpf: texto(pessoaFisica?.cpf),
      email: texto(pessoaFisica?.email),
      telefone: texto(pessoaFisica?.telefone),
      tipoTelefone: texto(pessoaFisica?.tipoTelefone),
      siteUrl: texto(pessoaFisica?.siteUrl),
      nascimento: texto(pessoaFisica?.nascimento),
      profissao: texto(pessoaFisica?.profissao),
      rendaMensal: texto(pessoaFisica?.rendaMensal),
      endereco: prepararEndereco(pessoaFisica?.endereco),
    },
    empresa: {
      razaoSocial: texto(empresa?.razaoSocial),
      nomeFantasia: texto(empresa?.nomeFantasia),
      cnpj: texto(empresa?.cnpj),
      email: texto(empresa?.email),
      telefone: texto(empresa?.telefone),
      tipoTelefone: texto(empresa?.tipoTelefone),
      faturamento: texto(empresa?.faturamento),
      faturamentoAnual: texto(empresa?.faturamentoAnual),
      siteUrl: texto(empresa?.siteUrl),
      tipoSocietario: texto(empresa?.tipoSocietario),
      dataFundacao: texto(empresa?.dataFundacao),
      endereco: prepararEndereco(empresa?.endereco),
    },
    representante: {
      nome: texto(representante?.nome),
      cpf: texto(representante?.cpf),
      email: texto(representante?.email),
      telefone: texto(representante?.telefone),
      tipoTelefone: texto(representante?.tipoTelefone),
      nascimento: texto(representante?.nascimento),
      profissao: texto(representante?.profissao),
      renda: texto(representante?.renda),
      rendaMensal: texto(representante?.rendaMensal),
      representanteLegal:
        representante?.representanteLegal === undefined || representante.representanteLegal === null
          ? ''
          : String(representante.representanteLegal),
      socioQsa:
        representante?.socioQsa === undefined || representante.socioQsa === null
          ? ''
          : String(representante.socioQsa),
      endereco: prepararEndereco(representante?.endereco),
    },
    contaBancaria: {
      titular: texto(conta?.titular),
      documento: texto(conta?.documento),
      tipoTitular: texto(conta?.tipoTitular),
      tipo: texto(conta?.tipo),
      banco: texto(conta?.banco),
      agencia: texto(conta?.agencia),
      digitoAgencia: texto(conta?.digitoAgencia),
      conta: texto(conta?.conta),
      digitoConta: texto(conta?.digitoConta),
    },
  }
}

function camposTexto(objeto: object) {
  return Object.fromEntries(
    Object.entries(objeto)
      .filter(([, valor]) => typeof valor === 'string')
      .map(([chave, valor]) => [chave, valor.trim() || null]),
  )
}

function camposEndereco(endereco: CamposEndereco) {
  return Object.fromEntries(
    Object.entries(endereco).map(([chave, valor]) => [chave, valor?.trim() || null]),
  ) as EnderecoCredenciamento
}

function dadosParaSalvar(): DadosCredenciamento {
  const atual = formulario.value!
  const conta = {
    ...camposTexto(atual.contaBancaria),
    tipoTitular: (atual.contaBancaria.tipoTitular || null) as TipoTitularConta | null,
    tipo: (atual.contaBancaria.tipo || null) as TipoContaBancaria | null,
  }
  if (atual.modalidade === 'INDIVIDUAL') {
    return {
      modalidade: atual.modalidade,
      pessoaFisica: {
        ...camposTexto(atual.pessoaFisica),
        tipoTelefone: (atual.pessoaFisica.tipoTelefone ||
          null) as TipoTelefoneCredenciamento | null,
        endereco: camposEndereco(atual.pessoaFisica.endereco),
      },
      contaBancaria: conta,
    }
  }

  return {
    modalidade: atual.modalidade,
    empresa: {
      ...camposTexto(atual.empresa),
      tipoTelefone: (atual.empresa.tipoTelefone || null) as TipoTelefoneCredenciamento | null,
      endereco: camposEndereco(atual.empresa.endereco),
    },
    representante: {
      ...camposTexto(atual.representante),
      tipoTelefone: (atual.representante.tipoTelefone || null) as TipoTelefoneCredenciamento | null,
      representanteLegal:
        atual.representante.representanteLegal === ''
          ? null
          : atual.representante.representanteLegal === 'true',
      socioQsa:
        atual.representante.socioQsa === '' ? null : atual.representante.socioQsa === 'true',
      endereco: camposEndereco(atual.representante.endereco),
    },
    contaBancaria: conta,
  }
}

const alterado = computed(() =>
  Boolean(formulario.value && JSON.stringify(dadosParaSalvar()) !== original.value),
)

async function carregar() {
  const consulta = ++consultaAtual
  const alvo = id.value
  carregando.value = true
  erro.value = ''
  aviso.value = ''
  confirmacaoNecessaria.value = undefined
  formulario.value = undefined
  try {
    const resposta = await api.consultar(alvo)
    if (consulta !== consultaAtual) return
    credenciamento.value = resposta
    formulario.value = criarFormulario(resposta.dados)
    original.value = JSON.stringify(dadosParaSalvar())
  } catch (falha) {
    if (consulta === consultaAtual) {
      erro.value =
        falha instanceof ErroApi ? falha.message : 'Não foi possível carregar o credenciamento.'
    }
  } finally {
    if (consulta === consultaAtual) carregando.value = false
  }
}

watch(id, () => void carregar(), { immediate: true })

function sair() {
  return router.push({ name: 'credenciamentos', query: route.query })
}

onBeforeRouteLeave(() => !alterado.value || window.confirm('Descartar as alterações não salvas?'))

async function salvar(confirmacao?: ConfirmacaoAlteracao) {
  const atual = credenciamento.value
  if (!atual || !formulario.value || salvando.value) return
  salvando.value = true
  erro.value = ''
  aviso.value = ''
  try {
    const resposta = await api.atualizar(id.value, dadosParaSalvar(), atual.versao, confirmacao)
    credenciamento.value = resposta
    formulario.value = criarFormulario(resposta.dados)
    original.value = JSON.stringify(dadosParaSalvar())
    confirmacaoNecessaria.value = undefined
    aviso.value = 'Credenciamento atualizado.'
  } catch (falha) {
    if (falha instanceof ErroApi && falha.codigo === 'CONFIRMAR_ALTERACAO_CREDENCIAMENTO') {
      confirmacaoNecessaria.value = falha.aprovado ?? false
    }
    erro.value =
      falha instanceof ErroApi ? falha.message : 'Não foi possível salvar o credenciamento.'
  } finally {
    salvando.value = false
  }
}

async function submeter(ambiente: AmbienteStone) {
  const atual = credenciamento.value
  if (!atual || submetendo.value) return
  submetendo.value = true
  erro.value = ''
  try {
    const resultado = await api.submeter(
      atual.id,
      ambiente,
      atual.versao,
      atual.recebedor.podeReenviar ? (atual.recebedor.tentativa ?? undefined) : undefined,
    )
    atual.recebedor = resultado
    aviso.value = resultado.orientacao ?? traduzirEnum('situacaoRecebedor', resultado.situacao)
    ambienteConfirmacao.value = undefined
  } catch (falha) {
    erro.value = falha instanceof ErroApi ? falha.message : 'Não foi possível submeter à Stone.'
  } finally {
    submetendo.value = false
  }
}
</script>

<template>
  <CabecalhoPagina
    titulo="Editar credenciamento"
    descricao="Atualize os dados do cadastro e acompanhe as pendências de envio."
  >
    <BotaoBase variante="discreto" @click="sair">Voltar à pesquisa</BotaoBase>
  </CabecalhoPagina>

  <p v-if="aviso" class="aviso" role="status">{{ aviso }}</p>
  <p v-if="erro" class="erro" role="alert">{{ erro }}</p>
  <p v-if="carregando" role="status">Carregando credenciamento…</p>
  <section
    v-else-if="credenciamento && formulario"
    class="pagina"
    :aria-busy="salvando || submetendo"
  >
    <form class="formulario" @submit.prevent="salvar()">
      <section class="secao">
        <h2>Dados do cadastro</h2>
        <p class="auxiliar">
          Última atualização:
          <time :datetime="credenciamento.atualizadoEm">
            {{ dataFormatada.format(new Date(credenciamento.atualizadoEm)) }}
          </time>
        </p>
        <CampoSelecao
          id="credenciamento-modalidade"
          v-model="formulario.modalidade"
          rotulo="Modalidade"
          :opcoes="modalidadeOpcoes"
          :disabled="salvando || submetendo"
        />
      </section>

      <section v-if="formulario.modalidade === 'INDIVIDUAL'" class="secao">
        <h2>Pessoa Física</h2>
        <div class="campos">
          <CampoTexto
            v-for="campo in pessoaFisicaCampos"
            :id="'credenciamento-pf-' + campo.chave"
            :key="campo.chave"
            v-model="formulario.pessoaFisica[campo.chave]"
            :rotulo="campo.rotulo"
            :tipo="campo.tipo"
            :maxlength="campo.maximo"
            :disabled="salvando || submetendo"
          />
          <CampoSelecao
            id="credenciamento-pf-tipo-telefone"
            v-model="formulario.pessoaFisica.tipoTelefone"
            rotulo="Tipo de telefone"
            :opcoes="telefoneOpcoes"
            :disabled="salvando || submetendo"
          />
        </div>
        <h3>Endereço</h3>
        <div class="campos">
          <CampoTexto
            v-for="campo in enderecoCampos"
            :id="'credenciamento-pf-endereco-' + campo.chave"
            :key="campo.chave"
            v-model="formulario.pessoaFisica.endereco[campo.chave]"
            :rotulo="campo.rotulo"
            :maxlength="campo.maximo"
            :disabled="salvando || submetendo"
          />
        </div>
      </section>

      <template v-else>
        <section class="secao">
          <h2>Empresa</h2>
          <div class="campos">
            <CampoTexto
              v-for="campo in empresaCampos"
              :id="'credenciamento-empresa-' + campo.chave"
              :key="campo.chave"
              v-model="formulario.empresa[campo.chave]"
              :rotulo="campo.rotulo"
              :tipo="campo.tipo"
              :maxlength="campo.maximo"
              :disabled="salvando || submetendo"
            />
            <CampoSelecao
              id="credenciamento-empresa-tipo-telefone"
              v-model="formulario.empresa.tipoTelefone"
              rotulo="Tipo de telefone"
              :opcoes="telefoneOpcoes"
              :disabled="salvando || submetendo"
            />
          </div>
          <h3>Endereço da empresa</h3>
          <div class="campos">
            <CampoTexto
              v-for="campo in enderecoCampos"
              :id="'credenciamento-empresa-endereco-' + campo.chave"
              :key="campo.chave"
              v-model="formulario.empresa.endereco[campo.chave]"
              :rotulo="campo.rotulo"
              :maxlength="campo.maximo"
              :disabled="salvando || submetendo"
            />
          </div>
        </section>

        <section class="secao">
          <h2>Representante</h2>
          <div class="campos">
            <CampoTexto
              v-for="campo in representanteCampos"
              :id="'credenciamento-representante-' + campo.chave"
              :key="campo.chave"
              v-model="formulario.representante[campo.chave]"
              :rotulo="campo.rotulo"
              :tipo="campo.tipo"
              :maxlength="campo.maximo"
              :disabled="salvando || submetendo"
            />
            <CampoSelecao
              id="credenciamento-representante-tipo-telefone"
              v-model="formulario.representante.tipoTelefone"
              rotulo="Tipo de telefone"
              :opcoes="telefoneOpcoes"
              :disabled="salvando || submetendo"
            />
            <CampoSelecao
              id="credenciamento-representante-legal"
              v-model="formulario.representante.representanteLegal"
              rotulo="Representante legal"
              :opcoes="booleanOpcoes"
              :disabled="salvando || submetendo"
            />
            <CampoSelecao
              id="credenciamento-representante-qsa"
              v-model="formulario.representante.socioQsa"
              rotulo="Sócio no QSA"
              :opcoes="booleanOpcoes"
              :disabled="salvando || submetendo"
            />
          </div>
          <h3>Endereço do representante</h3>
          <div class="campos">
            <CampoTexto
              v-for="campo in enderecoCampos"
              :id="'credenciamento-representante-endereco-' + campo.chave"
              :key="campo.chave"
              v-model="formulario.representante.endereco[campo.chave]"
              :rotulo="campo.rotulo"
              :maxlength="campo.maximo"
              :disabled="salvando || submetendo"
            />
          </div>
        </section>
      </template>

      <section class="secao">
        <h2>Conta bancária</h2>
        <div class="campos">
          <CampoTexto
            v-for="campo in contaCampos"
            :id="'credenciamento-conta-' + campo.chave"
            :key="campo.chave"
            v-model="formulario.contaBancaria[campo.chave]"
            :rotulo="campo.rotulo"
            :maxlength="campo.maximo"
            :disabled="salvando || submetendo"
          />
          <CampoSelecao
            id="credenciamento-conta-titular"
            v-model="formulario.contaBancaria.tipoTitular"
            rotulo="Tipo de titular"
            :opcoes="titularOpcoes"
            :disabled="salvando || submetendo"
          />
          <CampoSelecao
            id="credenciamento-conta-tipo"
            v-model="formulario.contaBancaria.tipo"
            rotulo="Tipo de conta"
            :opcoes="contaOpcoes"
            :disabled="salvando || submetendo"
          />
        </div>
      </section>

      <section class="secao">
        <h2>Validação do cadastro</h2>
        <p v-if="credenciamento.completude.apto" class="sucesso">Dados aptos para envio.</p>
        <p v-else class="auxiliar">Existem pendências que podem ser corrigidas neste formulário.</p>
        <ul v-if="!credenciamento.completude.apto" class="pendencias">
          <li
            v-for="pendencia in [
              ...credenciamento.completude.faltantes,
              ...credenciamento.completude.invalidos,
              ...credenciamento.completude.confirmacoes,
            ]"
            :key="pendencia.campo + pendencia.mensagem"
          >
            {{ pendencia.mensagem }} <span>({{ pendencia.campo }})</span>
          </li>
        </ul>
      </section>

      <section class="secao">
        <h2>Stone</h2>
        <p>
          Situação:
          <strong>{{
            credenciamento.recebedor.statusProvedor
              ? traduzirEnum('statusPagarme', credenciamento.recebedor.statusProvedor)
              : traduzirEnum('situacaoRecebedor', credenciamento.recebedor.situacao)
          }}</strong>
        </p>
        <p v-if="credenciamento.recebedor.orientacao" class="auxiliar">
          {{ credenciamento.recebedor.orientacao }}
        </p>
        <BotaoBase
          v-if="
            formulario.modalidade === 'INDIVIDUAL' &&
            credenciamento.recebedor.podeEnviar &&
            !alterado
          "
          variante="discreto"
          :desabilitado="salvando || submetendo || !credenciamento.completude.apto"
          @click="ambienteConfirmacao = credenciamento.recebedor.ambiente"
        >
          {{
            credenciamento.recebedor.podeReenviar
              ? 'Submeter atualização à Stone'
              : 'Submeter à Stone'
          }}
        </BotaoBase>
        <p v-else-if="formulario.modalidade === 'CORPORATION'" class="auxiliar">
          A submissão de Pessoa Jurídica ainda não está disponível na integração.
        </p>
      </section>

      <div class="acoes-formulario">
        <BotaoBase variante="discreto" :desabilitado="salvando || submetendo" @click="sair"
          >Voltar</BotaoBase
        >
        <BotaoBase tipo="submit" :carregando="salvando" :desabilitado="submetendo || !alterado">
          Salvar alterações
        </BotaoBase>
      </div>
    </form>
  </section>

  <DialogoBase
    v-if="confirmacaoNecessaria !== undefined"
    titulo="Confirmar alteração enviada à Stone"
    :ocupado="salvando"
    @fechar="confirmacaoNecessaria = undefined"
  >
    <p>
      {{
        confirmacaoNecessaria
          ? 'A aprovação já foi confirmada. Confirme que a alteração será aplicada a um cadastro aprovado.'
          : 'Os dados já foram submetidos. Confirme que deseja substituir a versão enviada.'
      }}
    </p>
    <div class="acoes-formulario">
      <BotaoBase
        variante="discreto"
        :desabilitado="salvando"
        @click="confirmacaoNecessaria = undefined"
        >Cancelar</BotaoBase
      >
      <BotaoBase
        :carregando="salvando"
        @click="salvar(confirmacaoNecessaria ? 'APROVACAO' : 'SUBMISSAO')"
      >
        Confirmar alteração
      </BotaoBase>
    </div>
  </DialogoBase>

  <DialogoBase
    v-if="ambienteConfirmacao"
    titulo="Confirmar envio para a Stone"
    :ocupado="submetendo"
    @fechar="ambienteConfirmacao = undefined"
  >
    <p>
      O envio chamará a conta Stone configurada no ambiente
      <strong>{{ traduzirEnum('ambienteStone', ambienteConfirmacao) }}</strong
      >.
    </p>
    <p>Será usado o cadastro salvo. Confirme apenas se os dados foram revisados.</p>
    <div class="acoes-formulario">
      <BotaoBase
        variante="discreto"
        :desabilitado="submetendo"
        @click="ambienteConfirmacao = undefined"
        >Cancelar</BotaoBase
      >
      <BotaoBase :carregando="submetendo" @click="submeter(ambienteConfirmacao)"
        >Confirmar envio</BotaoBase
      >
    </div>
  </DialogoBase>
</template>

<style scoped>
.pagina {
  display: grid;
  gap: var(--espaco-5);
}
.formulario {
  display: grid;
  gap: var(--espaco-5);
}
.secao {
  display: grid;
  gap: var(--espaco-4);
  padding: var(--espaco-5);
  border: var(--borda-fina) solid var(--cor-borda);
  border-radius: var(--raio-md);
  background: var(--cor-superficie);
  box-shadow: var(--sombra-card);
}
.secao h2 {
  font-size: var(--fonte-lg);
}
.secao h3 {
  margin-top: var(--espaco-2);
  font-size: var(--fonte-md);
}
.campos {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 14rem), 1fr));
  gap: var(--espaco-4);
}
.auxiliar {
  color: var(--cor-texto-secundario);
  font-size: var(--fonte-sm);
  line-height: 1.5;
}
.sucesso {
  color: var(--cor-sucesso);
}
.pendencias {
  display: grid;
  gap: var(--espaco-2);
  padding-left: var(--espaco-5);
  color: var(--cor-texto-secundario);
}
.pendencias span {
  font-size: var(--fonte-xs);
}
.acoes-formulario {
  display: flex;
  justify-content: flex-end;
  flex-wrap: wrap;
  gap: var(--espaco-3);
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
</style>
