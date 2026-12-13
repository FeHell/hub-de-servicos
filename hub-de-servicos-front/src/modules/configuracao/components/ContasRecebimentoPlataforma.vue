<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import BotaoBase from '@/components/ui/BotaoBase.vue'
import CampoSelecao from '@/components/ui/CampoSelecao.vue'
import CampoTexto from '@/components/ui/CampoTexto.vue'
import EnderecoCredenciamentoFormulario from '@/modules/credenciamento/components/EnderecoCredenciamentoFormulario.vue'
import SeletorBancoCredenciamento from '@/modules/credenciamento/components/SeletorBancoCredenciamento.vue'
import {
  documentoParaBackend,
  dinheiroParaBackend,
  mascararEntrada,
  telefoneParaBackend,
  type MascaraCredenciamento,
} from '@/modules/credenciamento/mascarasCredenciamento'
import { ErroApi } from '@/services/clienteHttp'
import { opcoesEnum, traduzirEnum } from '@/shared/traducoes/enums'
import type {
  ContaBancariaCredenciamento,
  DadosCredenciamento,
  EmpresaCredenciamento,
  EnderecoCredenciamento,
  PessoaFisicaCredenciamento,
  RepresentanteCredenciamento,
  TipoContaBancaria,
  TipoTelefoneCredenciamento,
  TipoTitularConta,
} from '@/modules/credenciamento/contratos'
import {
  useConfiguracaoApi,
  type AmbienteContaRecebimento,
  type ContaRecebimentoPlataforma,
} from '../services/configuracaoApi'

interface Endereco {
  cep: string
  logradouro: string
  numero: string
  complemento: string
  bairro: string
  cidade: string
  uf: string
  pontoReferencia: string
}
interface PessoaFisica {
  nome: string
  cpf: string
  email: string
  telefone: string
  tipoTelefone: string
  siteUrl: string
  nascimento: string
  profissao: string
  rendaMensal: string
  endereco: Endereco
}
interface Empresa {
  razaoSocial: string
  nomeFantasia: string
  cnpj: string
  email: string
  telefone: string
  tipoTelefone: string
  faturamentoAnual: string
  siteUrl: string
  tipoSocietario: string
  dataFundacao: string
  endereco: Endereco
}
interface Representante {
  nome: string
  cpf: string
  email: string
  telefone: string
  tipoTelefone: string
  nascimento: string
  profissao: string
  rendaMensal: string
  representanteLegal: string
  socioQsa: string
  endereco: Endereco
}
interface Banco {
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
interface Formulario {
  modalidade: 'INDIVIDUAL' | 'CORPORATION'
  pessoaFisica: PessoaFisica
  empresa: Empresa
  representante: Representante
  contaBancaria: Banco
}
type ChaveTexto<T> = { [K in keyof T]: T[K] extends string ? K : never }[keyof T]
type Campo<T> = {
  chave: ChaveTexto<T>
  rotulo: string
  tipo?: 'text' | 'email' | 'date' | 'tel'
  maximo?: number
  mascara?: MascaraCredenciamento
}

const api = useConfiguracaoApi()
const ambientes: AmbienteContaRecebimento[] = ['DEV', 'PROD']
const contas = ref<Partial<Record<AmbienteContaRecebimento, ContaRecebimentoPlataforma>>>({})
const modoGlobal = ref<boolean>()
const editando = ref<AmbienteContaRecebimento>()
const carregando = ref(true)
const processando = ref<AmbienteContaRecebimento>()
const erro = ref('')
const aviso = ref('')
const formulario = reactive<Formulario>(criarFormulario())
const modoAtivo = computed(() =>
  modoGlobal.value === undefined ? '' : modoGlobal.value ? 'DEV' : 'PROD',
)
const formatadores: Record<MascaraCredenciamento, (valor: string) => string> = {
  cpf: (valor) => mascararEntrada(valor, 'cpf'),
  cnpj: (valor) => mascararEntrada(valor, 'cnpj'),
  documento: (valor) => mascararEntrada(valor, 'documento'),
  telefone: (valor) => mascararEntrada(valor, 'telefone'),
  cep: (valor) => mascararEntrada(valor, 'cep'),
  moeda: (valor) => mascararEntrada(valor, 'moeda'),
}
const formatarDocumentoDinamico = formatadores.documento
function formatador(mascara?: MascaraCredenciamento) {
  return mascara ? formatadores[mascara] : undefined
}

const modalidades = opcoesEnum('modalidadeCredenciamento')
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
  { valor: '', texto: 'Selecione' },
  { valor: 'true', texto: 'Sim' },
  { valor: 'false', texto: 'Não' },
]
const pfCampos: Campo<PessoaFisica>[] = [
  { chave: 'nome', rotulo: 'Nome completo', maximo: 160 },
  { chave: 'cpf', rotulo: 'CPF', maximo: 14, mascara: 'cpf' },
  { chave: 'email', rotulo: 'E-mail', tipo: 'email', maximo: 254 },
  { chave: 'telefone', rotulo: 'Telefone', tipo: 'tel', maximo: 15, mascara: 'telefone' },
  { chave: 'siteUrl', rotulo: 'Site', maximo: 2048 },
  { chave: 'nascimento', rotulo: 'Data de nascimento', tipo: 'date' },
  { chave: 'profissao', rotulo: 'Profissão', maximo: 100 },
  { chave: 'rendaMensal', rotulo: 'Renda mensal (R$)', maximo: 24, mascara: 'moeda' },
]
const empresaCampos: Campo<Empresa>[] = [
  { chave: 'razaoSocial', rotulo: 'Razão social', maximo: 160 },
  { chave: 'nomeFantasia', rotulo: 'Nome fantasia', maximo: 160 },
  { chave: 'cnpj', rotulo: 'CNPJ', maximo: 18, mascara: 'cnpj' },
  { chave: 'email', rotulo: 'E-mail', tipo: 'email', maximo: 254 },
  { chave: 'telefone', rotulo: 'Telefone', tipo: 'tel', maximo: 15, mascara: 'telefone' },
  { chave: 'faturamentoAnual', rotulo: 'Faturamento anual (R$)', maximo: 24, mascara: 'moeda' },
  { chave: 'siteUrl', rotulo: 'Site', maximo: 2048 },
  { chave: 'tipoSocietario', rotulo: 'Tipo societário', maximo: 100 },
  { chave: 'dataFundacao', rotulo: 'Data de fundação', tipo: 'date' },
]
const representanteCampos: Campo<Representante>[] = [
  { chave: 'nome', rotulo: 'Nome completo', maximo: 160 },
  { chave: 'cpf', rotulo: 'CPF', maximo: 14, mascara: 'cpf' },
  { chave: 'email', rotulo: 'E-mail', tipo: 'email', maximo: 254 },
  { chave: 'telefone', rotulo: 'Telefone', tipo: 'tel', maximo: 15, mascara: 'telefone' },
  { chave: 'nascimento', rotulo: 'Data de nascimento', tipo: 'date' },
  { chave: 'profissao', rotulo: 'Profissão', maximo: 100 },
  { chave: 'rendaMensal', rotulo: 'Renda mensal (R$)', maximo: 24, mascara: 'moeda' },
]
const bancoCampos: Campo<Banco>[] = [
  { chave: 'agencia', rotulo: 'Agência', maximo: 20 },
  { chave: 'digitoAgencia', rotulo: 'Dígito da agência', maximo: 4 },
  { chave: 'conta', rotulo: 'Conta', maximo: 30 },
  { chave: 'digitoConta', rotulo: 'Dígito da conta', maximo: 4 },
]

function texto(valor: unknown) {
  return valor === null || valor === undefined ? '' : String(valor)
}

function endereco(dados?: EnderecoCredenciamento | null): Endereco {
  return {
    cep: texto(dados?.cep),
    logradouro: texto(dados?.logradouro),
    numero: texto(dados?.numero),
    complemento: texto(dados?.complemento),
    bairro: texto(dados?.bairro),
    cidade: texto(dados?.cidade),
    uf: texto(dados?.uf),
    pontoReferencia: texto(dados?.pontoReferencia),
  }
}

function criarFormulario(dados?: DadosCredenciamento | null): Formulario {
  const pf = dados?.pessoaFisica
  const empresa = dados?.empresa
  const representante = dados?.representante
  const conta = dados?.contaBancaria
  return {
    modalidade: dados?.modalidade === 'CORPORATION' ? 'CORPORATION' : 'INDIVIDUAL',
    pessoaFisica: {
      nome: texto(pf?.nome),
      cpf: texto(pf?.cpf),
      email: texto(pf?.email),
      telefone: texto(pf?.telefone),
      tipoTelefone: texto(pf?.tipoTelefone),
      siteUrl: texto(pf?.siteUrl),
      nascimento: texto(pf?.nascimento),
      profissao: texto(pf?.profissao),
      rendaMensal: texto(pf?.rendaMensal),
      endereco: endereco(pf?.endereco),
    },
    empresa: {
      razaoSocial: texto(empresa?.razaoSocial),
      nomeFantasia: texto(empresa?.nomeFantasia),
      cnpj: texto(empresa?.cnpj),
      email: texto(empresa?.email),
      telefone: texto(empresa?.telefone),
      tipoTelefone: texto(empresa?.tipoTelefone),
      faturamentoAnual: texto(empresa?.faturamentoAnual ?? empresa?.faturamento),
      siteUrl: texto(empresa?.siteUrl),
      tipoSocietario: texto(empresa?.tipoSocietario),
      dataFundacao: texto(empresa?.dataFundacao),
      endereco: endereco(empresa?.endereco),
    },
    representante: {
      nome: texto(representante?.nome),
      cpf: texto(representante?.cpf),
      email: texto(representante?.email),
      telefone: texto(representante?.telefone),
      tipoTelefone: texto(representante?.tipoTelefone),
      nascimento: texto(representante?.nascimento),
      profissao: texto(representante?.profissao),
      rendaMensal: texto(representante?.rendaMensal ?? representante?.renda),
      representanteLegal:
        representante?.representanteLegal == null ? '' : String(representante.representanteLegal),
      socioQsa: representante?.socioQsa == null ? '' : String(representante.socioQsa),
      endereco: endereco(representante?.endereco),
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

function objetoTexto(objeto: object) {
  return Object.fromEntries(
    Object.entries(objeto).map(([chave, valor]) => [
      chave,
      typeof valor === 'string' ? valor.trim() || null : valor,
    ]),
  )
}

function objetoEndereco(valor: Endereco): EnderecoCredenciamento {
  const cep = valor.cep.replace(/\D/g, '')
  return {
    cep: cep || null,
    logradouro: valor.logradouro.trim() || null,
    numero: valor.numero.trim() || null,
    complemento: valor.complemento.trim() || null,
    bairro: valor.bairro.trim() || null,
    cidade: valor.cidade.trim() || null,
    uf: valor.uf.trim().toUpperCase() || null,
    pontoReferencia: valor.pontoReferencia.trim() || null,
  }
}

function dadosParaSalvar(): DadosCredenciamento {
  const contaBancaria = {
    ...objetoTexto(formulario.contaBancaria),
    documento: documentoParaBackend(formulario.contaBancaria.documento) || null,
    tipo: (formulario.contaBancaria.tipo || null) as TipoContaBancaria | null,
    tipoTitular: (formulario.contaBancaria.tipoTitular || null) as TipoTitularConta | null,
  } as ContaBancariaCredenciamento
  if (formulario.modalidade === 'INDIVIDUAL') {
    return {
      modalidade: 'INDIVIDUAL',
      pessoaFisica: {
        ...objetoTexto(formulario.pessoaFisica),
        cpf: documentoParaBackend(formulario.pessoaFisica.cpf) || null,
        telefone: telefoneParaBackend(formulario.pessoaFisica.telefone) || null,
        rendaMensal: dinheiroParaBackend(formulario.pessoaFisica.rendaMensal),
        tipoTelefone: (formulario.pessoaFisica.tipoTelefone ||
          null) as TipoTelefoneCredenciamento | null,
        endereco: objetoEndereco(formulario.pessoaFisica.endereco),
      } as PessoaFisicaCredenciamento,
      contaBancaria,
    }
  }
  return {
    modalidade: 'CORPORATION',
    empresa: {
      ...objetoTexto(formulario.empresa),
      cnpj: documentoParaBackend(formulario.empresa.cnpj) || null,
      telefone: telefoneParaBackend(formulario.empresa.telefone) || null,
      faturamentoAnual: dinheiroParaBackend(formulario.empresa.faturamentoAnual),
      tipoTelefone: (formulario.empresa.tipoTelefone || null) as TipoTelefoneCredenciamento | null,
      endereco: objetoEndereco(formulario.empresa.endereco),
    } as EmpresaCredenciamento,
    representante: {
      ...objetoTexto(formulario.representante),
      cpf: documentoParaBackend(formulario.representante.cpf) || null,
      telefone: telefoneParaBackend(formulario.representante.telefone) || null,
      rendaMensal: dinheiroParaBackend(formulario.representante.rendaMensal),
      tipoTelefone: (formulario.representante.tipoTelefone ||
        null) as TipoTelefoneCredenciamento | null,
      representanteLegal:
        formulario.representante.representanteLegal === ''
          ? null
          : formulario.representante.representanteLegal === 'true',
      socioQsa:
        formulario.representante.socioQsa === ''
          ? null
          : formulario.representante.socioQsa === 'true',
      endereco: objetoEndereco(formulario.representante.endereco),
    } as RepresentanteCredenciamento,
    contaBancaria,
  }
}

function preencher(alvo: Formulario, origem: Formulario) {
  Object.assign(alvo, origem)
}

async function carregar() {
  carregando.value = true
  erro.value = ''
  try {
    const [dev, prod, global] = await Promise.all([
      api.consultarContaRecebimento('DEV'),
      api.consultarContaRecebimento('PROD'),
      api.consultarDevMode(),
    ])
    contas.value = { DEV: dev, PROD: prod }
    modoGlobal.value = global.devMode
  } catch (falha) {
    erro.value =
      falha instanceof ErroApi
        ? falha.message
        : 'Não foi possível consultar as contas de recebimento.'
  } finally {
    carregando.value = false
  }
}

function abrir(ambiente: AmbienteContaRecebimento) {
  const conta = contas.value[ambiente]
  preencher(formulario, criarFormulario(conta?.dados))
  editando.value = ambiente
  erro.value = ''
  aviso.value = ''
}

function cancelar() {
  editando.value = undefined
  erro.value = ''
}

async function salvar(ambiente: AmbienteContaRecebimento) {
  if (processando.value) return
  processando.value = ambiente
  erro.value = ''
  aviso.value = ''
  try {
    const resposta = await api.salvarContaRecebimento(ambiente, dadosParaSalvar())
    contas.value = { ...contas.value, [ambiente]: resposta }
    editando.value = undefined
    aviso.value = resposta.aprovada
      ? `Conta ${ambiente} aprovada; alterações bancárias confirmadas.`
      : `Cadastro ${ambiente} enviado à Pagar.me. A situação pode ser consultada nesta tela.`
  } catch (falha) {
    erro.value =
      falha instanceof ErroApi ? falha.message : 'Não foi possível enviar os dados à Pagar.me.'
  } finally {
    processando.value = undefined
  }
}

async function consultarAndamento(ambiente: AmbienteContaRecebimento) {
  if (processando.value) return
  processando.value = ambiente
  erro.value = ''
  aviso.value = ''
  try {
    const resposta = await api.consultarAndamentoContaRecebimento(ambiente)
    contas.value = { ...contas.value, [ambiente]: resposta }
    aviso.value = resposta.aprovada
      ? `A conta ${ambiente} está aprovada na Pagar.me.`
      : `Situação ${ambiente}: ${traduzirSituacao(resposta)}.`
  } catch (falha) {
    erro.value = falha instanceof ErroApi ? falha.message : 'Não foi possível consultar a Pagar.me.'
  } finally {
    processando.value = undefined
  }
}

async function excluir(ambiente: AmbienteContaRecebimento) {
  if (processando.value) return
  const confirmado = window.confirm(
    `Desvincular a conta ${ambiente}? Os dados serão removidos da plataforma, mas a Pagar.me não oferece exclusão remota por esta integração.`,
  )
  if (!confirmado) return
  processando.value = ambiente
  erro.value = ''
  aviso.value = ''
  try {
    const resposta = await api.excluirContaRecebimento(ambiente)
    contas.value = { ...contas.value, [ambiente]: resposta }
    if (editando.value === ambiente) editando.value = undefined
    aviso.value = `Conta ${ambiente} desvinculada localmente. O registro na Pagar.me permanece disponível no provedor.`
  } catch (falha) {
    erro.value = falha instanceof ErroApi ? falha.message : 'Não foi possível desvincular a conta.'
  } finally {
    processando.value = undefined
  }
}

function traduzirSituacao(conta?: ContaRecebimentoPlataforma) {
  if (!conta) return 'indisponível'
  if (conta.statusProvedor) return traduzirEnum('statusPagarme', conta.statusProvedor)
  const rotulos: Record<string, string> = {
    NAO_CADASTRADO: 'não cadastrada',
    EM_ANALISE: 'em análise',
    FALHA: 'falha no envio',
    INDETERMINADO: 'resultado indeterminado',
    CRIADO: 'recebedor criado',
    EXCLUIDO: 'desvinculada',
  }
  return rotulos[conta.situacao] ?? 'não identificada'
}

const situacaoConta = (ambiente: AmbienteContaRecebimento) => contas.value[ambiente]
const editarIdentificacao = (ambiente: AmbienteContaRecebimento) =>
  !situacaoConta(ambiente)?.idRecebedor
const possuiCadastro = (conta?: ContaRecebimentoPlataforma) =>
  Boolean(conta && conta.situacao !== 'NAO_CADASTRADO' && conta.situacao !== 'EXCLUIDO')

onMounted(() => void carregar())
</script>

<template>
  <section class="contas" aria-labelledby="titulo-contas" :aria-busy="carregando">
    <div class="cabecalho">
      <div>
        <h4 id="titulo-contas">Conta de recebimentos da plataforma</h4>
        <p>
          Cadastre o recebedor que ficará disponível para futuras transações quando for aprovado.
        </p>
      </div>
      <p v-if="modoAtivo" class="modo">
        Ambiente global em uso: <strong>{{ modoAtivo }}</strong>
      </p>
    </div>
    <p v-if="carregando" role="status">Consultando contas de recebimento…</p>
    <div class="ambientes">
      <article v-for="ambiente in ambientes" :key="ambiente" class="ambiente">
        <div class="ambiente__cabecalho">
          <h5>{{ ambiente === 'DEV' ? 'Desenvolvimento (DEV)' : 'Produção (PROD)' }}</h5>
          <span v-if="modoAtivo === ambiente" class="ativo">Em uso</span>
        </div>
        <p class="estado">
          <strong>{{
            situacaoConta(ambiente)?.aprovada
              ? 'Aprovada'
              : traduzirSituacao(situacaoConta(ambiente)!)
          }}</strong>
        </p>
        <p v-if="situacaoConta(ambiente)?.idRecebedor" class="estado">
          Recebedor: <code>{{ situacaoConta(ambiente)?.idRecebedor }}</code>
        </p>
        <p v-if="situacaoConta(ambiente)?.camposRecusados.length" class="estado">
          Confira os campos recusados: {{ situacaoConta(ambiente)?.camposRecusados.join(', ') }}.
        </p>
        <p v-if="situacaoConta(ambiente)?.erro" class="estado">
          Resultado: {{ situacaoConta(ambiente)!.erro }}
        </p>
        <div class="acoes">
          <BotaoBase
            v-if="!possuiCadastro(situacaoConta(ambiente))"
            variante="discreto"
            :desabilitado="!!processando"
            @click="abrir(ambiente)"
          >
            Cadastrar conta para recebimentos
          </BotaoBase>
          <BotaoBase
            v-else-if="!situacaoConta(ambiente)?.idRecebedor || situacaoConta(ambiente)?.aprovada"
            variante="discreto"
            :desabilitado="!!processando"
            @click="abrir(ambiente)"
          >
            {{
              situacaoConta(ambiente)?.idRecebedor ? 'Alterar conta bancária' : 'Corrigir cadastro'
            }}
          </BotaoBase>
          <BotaoBase
            v-if="possuiCadastro(situacaoConta(ambiente))"
            variante="discreto"
            :desabilitado="!!processando"
            :carregando="processando === ambiente"
            @click="consultarAndamento(ambiente)"
          >
            Consultar andamento
          </BotaoBase>
          <BotaoBase
            v-if="possuiCadastro(situacaoConta(ambiente))"
            variante="discreto"
            :desabilitado="!!processando"
            @click="excluir(ambiente)"
          >
            Desvincular conta
          </BotaoBase>
        </div>
        <div v-if="editando === ambiente" class="formulario" @keydown.enter.prevent>
          <h6>
            {{
              situacaoConta(ambiente)?.idRecebedor
                ? 'Alterar dados bancários'
                : 'Dados para credenciamento'
            }}
          </h6>
          <p v-if="situacaoConta(ambiente)?.idRecebedor" class="estado">
            A Pagar.me permite atualizar os dados bancários do recebedor aprovado. Os dados
            cadastrais já aprovados ficam bloqueados.
          </p>
          <CampoSelecao
            id="plataforma-modalidade"
            v-model="formulario.modalidade"
            rotulo="Modalidade"
            :opcoes="modalidades"
            :disabled="!!processando || !editarIdentificacao(ambiente)"
          />
          <fieldset v-if="formulario.modalidade === 'INDIVIDUAL'" class="grupo">
            <legend>Pessoa física</legend>
            <template v-for="campo in pfCampos" :key="String(campo.chave)">
              <CampoSelecao
                v-if="campo.chave === 'telefone'"
                id="plataforma-pf-tipo-telefone"
                v-model="formulario.pessoaFisica.tipoTelefone"
                rotulo="Tipo de telefone"
                :opcoes="telefoneOpcoes"
                :disabled="!!processando || !editarIdentificacao(ambiente)"
              />
              <CampoTexto
                :id="'plataforma-pf-' + String(campo.chave)"
                v-model="formulario.pessoaFisica[campo.chave]"
                :rotulo="campo.rotulo"
                :tipo="campo.tipo"
                :maxlength="campo.maximo"
                :formatar-entrada="formatador(campo.mascara)"
                :entrada-numerica="['cpf', 'telefone', 'moeda'].includes(campo.mascara || '')"
                :cursor-alfanumerico="campo.mascara === 'cnpj'"
                :limpar-ao-apagar-ultimo="campo.mascara === 'moeda'"
                :disabled="!!processando || !editarIdentificacao(ambiente)"
              />
            </template>
            <EnderecoCredenciamentoFormulario
              v-model="formulario.pessoaFisica.endereco"
              id-prefixo="plataforma-pf-endereco"
              :disabled="!!processando || !editarIdentificacao(ambiente)"
            />
          </fieldset>
          <template v-else>
            <fieldset class="grupo">
              <legend>Empresa</legend>
              <template v-for="campo in empresaCampos" :key="String(campo.chave)">
                <CampoSelecao
                  v-if="campo.chave === 'telefone'"
                  id="plataforma-empresa-tipo-telefone"
                  v-model="formulario.empresa.tipoTelefone"
                  rotulo="Tipo de telefone"
                  :opcoes="telefoneOpcoes"
                  :disabled="!!processando || !editarIdentificacao(ambiente)"
                />
                <CampoTexto
                  :id="'plataforma-empresa-' + String(campo.chave)"
                  v-model="formulario.empresa[campo.chave]"
                  :rotulo="campo.rotulo"
                  :tipo="campo.tipo"
                  :maxlength="campo.maximo"
                  :formatar-entrada="formatador(campo.mascara)"
                  :entrada-numerica="['cpf', 'telefone', 'moeda'].includes(campo.mascara || '')"
                  :cursor-alfanumerico="campo.mascara === 'cnpj'"
                  :limpar-ao-apagar-ultimo="campo.mascara === 'moeda'"
                  :disabled="!!processando || !editarIdentificacao(ambiente)"
                />
              </template>
              <EnderecoCredenciamentoFormulario
                v-model="formulario.empresa.endereco"
                id-prefixo="plataforma-empresa-endereco"
                :disabled="!!processando || !editarIdentificacao(ambiente)"
              />
            </fieldset>
            <fieldset class="grupo">
              <legend>Representante legal</legend>
              <template v-for="campo in representanteCampos" :key="String(campo.chave)">
                <CampoSelecao
                  v-if="campo.chave === 'telefone'"
                  id="plataforma-representante-tipo-telefone"
                  v-model="formulario.representante.tipoTelefone"
                  rotulo="Tipo de telefone"
                  :opcoes="telefoneOpcoes"
                  :disabled="!!processando || !editarIdentificacao(ambiente)"
                />
                <CampoTexto
                  :id="'plataforma-representante-' + String(campo.chave)"
                  v-model="formulario.representante[campo.chave]"
                  :rotulo="campo.rotulo"
                  :tipo="campo.tipo"
                  :maxlength="campo.maximo"
                  :formatar-entrada="formatador(campo.mascara)"
                  :entrada-numerica="['cpf', 'telefone', 'moeda'].includes(campo.mascara || '')"
                  :cursor-alfanumerico="campo.mascara === 'cnpj'"
                  :limpar-ao-apagar-ultimo="campo.mascara === 'moeda'"
                  :disabled="!!processando || !editarIdentificacao(ambiente)"
                />
              </template>
              <CampoSelecao
                id="plataforma-representante-legal"
                v-model="formulario.representante.representanteLegal"
                rotulo="Representante legal"
                :opcoes="booleanOpcoes"
                :disabled="!!processando || !editarIdentificacao(ambiente)"
              />
              <CampoSelecao
                id="plataforma-representante-qsa"
                v-model="formulario.representante.socioQsa"
                rotulo="Sócio qualificado no QSA"
                :opcoes="booleanOpcoes"
                :disabled="!!processando || !editarIdentificacao(ambiente)"
              />
              <EnderecoCredenciamentoFormulario
                v-model="formulario.representante.endereco"
                id-prefixo="plataforma-representante-endereco"
                :disabled="!!processando || !editarIdentificacao(ambiente)"
              />
            </fieldset>
          </template>
          <fieldset class="grupo">
            <legend>Conta bancária para recebimentos</legend>
            <CampoTexto
              id="plataforma-banco-titular-nome"
              v-model="formulario.contaBancaria.titular"
              rotulo="Titular da conta"
              maxlength="160"
              :disabled="!!processando"
            />
            <CampoTexto
              id="plataforma-banco-documento"
              v-model="formulario.contaBancaria.documento"
              rotulo="Documento do titular"
              maxlength="18"
              :formatar-entrada="formatarDocumentoDinamico"
              cursor-alfanumerico
              :disabled="!!processando"
            />
            <SeletorBancoCredenciamento
              id="plataforma-banco-codigo"
              v-model="formulario.contaBancaria.banco"
              rotulo="Banco"
              :disabled="!!processando"
            />
            <CampoTexto
              v-for="campo in bancoCampos"
              :id="'plataforma-banco-' + String(campo.chave)"
              :key="String(campo.chave)"
              v-model="formulario.contaBancaria[campo.chave]"
              :rotulo="campo.rotulo"
              :maxlength="campo.maximo"
              :disabled="!!processando"
            />
            <CampoSelecao
              id="plataforma-banco-tipo-titular"
              v-model="formulario.contaBancaria.tipoTitular"
              rotulo="Tipo de titular"
              :opcoes="titularOpcoes"
              :disabled="!!processando"
            />
            <CampoSelecao
              id="plataforma-banco-tipo"
              v-model="formulario.contaBancaria.tipo"
              rotulo="Tipo de conta"
              :opcoes="contaOpcoes"
              :disabled="!!processando"
            />
          </fieldset>
          <div class="acoes">
            <BotaoBase
              :desabilitado="!!processando"
              :carregando="processando === ambiente"
              @click="salvar(ambiente)"
            >
              {{
                situacaoConta(ambiente)?.idRecebedor
                  ? 'Salvar alteração bancária'
                  : 'Enviar cadastro à Pagar.me'
              }}
            </BotaoBase>
            <BotaoBase variante="discreto" :desabilitado="!!processando" @click="cancelar"
              >Cancelar</BotaoBase
            >
          </div>
        </div>
      </article>
    </div>
    <p v-if="erro" class="erro" role="alert">{{ erro }}</p>
    <p v-if="aviso" role="status">{{ aviso }}</p>
    <p class="estado">
      A conta DEV será usada quando o ambiente global estiver em DEV; a conta PROD será usada quando
      o ambiente global estiver em PROD.
    </p>
    <p v-if="!carregando" class="estado">
      Os dados cadastrais e bancários são armazenados criptografados no backend. A exclusão
      desvincula a conta localmente; a API atual não remove o recebedor na Pagar.me.
    </p>
  </section>
</template>

<style scoped>
.contas,
.ambiente,
.formulario,
.grupo {
  display: grid;
  gap: var(--espaco-3);
}
.contas {
  border-top: var(--borda-fina) solid var(--cor-borda);
  padding-top: var(--espaco-4);
}
.cabecalho,
.ambiente__cabecalho,
.acoes {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--espaco-3);
  flex-wrap: wrap;
}
.ambientes {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(16rem, 1fr));
  gap: var(--espaco-3);
}
.ambiente,
.formulario {
  border: var(--borda-fina) solid var(--cor-borda);
  border-radius: var(--raio-sm);
  padding: var(--espaco-4);
}
.grupo {
  border: var(--borda-fina) solid var(--cor-borda);
  border-radius: var(--raio-sm);
  padding: var(--espaco-4);
}
.grade-endereco {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(12rem, 1fr));
  gap: var(--espaco-3);
}
.estado,
.modo {
  color: var(--cor-texto-secundario);
  font-size: var(--fonte-sm);
}
.ativo {
  color: var(--cor-sucesso);
  font-weight: var(--peso-forte);
}
.erro {
  color: var(--cor-erro);
}
code {
  overflow-wrap: anywhere;
}
</style>
