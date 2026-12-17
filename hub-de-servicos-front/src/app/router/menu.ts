import type { RouteRecordRaw } from 'vue-router'
import type IconeBase from '@/components/ui/IconeBase.vue'

type Icone = InstanceType<typeof IconeBase>['$props']['nome']
type Tela = {
  nome: string
  caminho: string
  titulo: string
  componente: NonNullable<RouteRecordRaw['component']>
}

type TelaMenu = Tela & {
  icone: Icone
  permissao?: string
  internas?: Tela[]
}

type GrupoMenu = {
  id: string
  titulo: string
  icone: Icone
  telas: TelaMenu[]
}

const administrar = 'PLATAFORMA_ADMINISTRAR'
const cadastroUsuario = () => import('@/modules/usuarios/pages/UsuarioEdicao.vue')
const credenciamentoEdicao = () => import('@/modules/credenciamento/pages/CredenciamentoEdicao.vue')

export const atalhosMenu: TelaMenu[] = [
  {
    nome: 'inicio',
    caminho: '',
    titulo: 'Início',
    icone: 'inicio',
    componente: () => import('@/modules/inicio/pages/InicioPagina.vue'),
  },
  {
    nome: 'aparencia',
    caminho: 'configuracoes/aparencia',
    titulo: 'Aparência',
    icone: 'paleta',
    componente: () => import('@/modules/aparencia/pages/AparenciaPagina.vue'),
  },
]

export const gruposMenu: GrupoMenu[] = [
  {
    id: 'marketing',
    titulo: 'Marketing',
    icone: 'grafico',
    telas: [
      {
        nome: 'marketing-mensagens',
        caminho: 'marketing/mensagens',
        titulo: 'Notificações push',
        icone: 'grafico',
        componente: () => import('@/modules/marketing/pages/MensagensPushPesquisa.vue'),
        internas: [
          {
            nome: 'marketing-mensagem-nova',
            caminho: 'marketing/mensagens/nova',
            titulo: 'Nova mensagem',
            componente: () => import('@/modules/marketing/pages/MensagemPushEdicao.vue'),
          },
          {
            nome: 'marketing-mensagem-editar',
            caminho: 'marketing/mensagens/:id/editar',
            titulo: 'Editar mensagem',
            componente: () => import('@/modules/marketing/pages/MensagemPushEdicao.vue'),
          },
        ],
        permissao: administrar,
      },
      {
        nome: 'marketing-oportunidades',
        caminho: 'marketing/oportunidades',
        titulo: 'Oportunidades de trabalho',
        icone: 'cadastros',
        componente: () => import('@/modules/marketing/pages/OportunidadesPesquisa.vue'),
        internas: [
          {
            nome: 'marketing-oportunidade-detalhe',
            caminho: 'marketing/oportunidades/:id',
            titulo: 'Detalhe da oportunidade',
            componente: () => import('@/modules/marketing/pages/OportunidadeDetalhe.vue'),
          },
        ],
        permissao: administrar,
      },
    ],
  },
  {
    id: 'cadastros',
    titulo: 'Cadastros',
    icone: 'cadastros',
    telas: [
      {
        nome: 'usuarios',
        caminho: 'cadastros/usuarios',
        titulo: 'Usuários',
        icone: 'usuario',
        componente: () => import('@/modules/usuarios/pages/UsuariosPesquisa.vue'),
        internas: [
          {
            nome: 'usuarios-novo',
            caminho: 'cadastros/usuarios/novo',
            titulo: 'Novo usuário',
            componente: cadastroUsuario,
          },
          {
            nome: 'usuarios-editar',
            caminho: 'cadastros/usuarios/:id/editar',
            titulo: 'Editar usuário',
            componente: cadastroUsuario,
          },
        ],
        permissao: administrar,
      },
      {
        nome: 'credenciamentos',
        caminho: 'cadastros/credenciamentos',
        titulo: 'Credenciamento',
        icone: 'cadastros',
        componente: () => import('@/modules/credenciamento/pages/CredenciamentosPesquisa.vue'),
        internas: [
          {
            nome: 'credenciamentos-editar',
            caminho: 'cadastros/credenciamentos/:id/editar',
            titulo: 'Editar credenciamento',
            componente: credenciamentoEdicao,
          },
        ],
        permissao: administrar,
      },
    ],
  },
  {
    id: 'relatorios',
    titulo: 'Relatórios',
    icone: 'grafico',
    telas: [
      {
        nome: 'dashboard-usuarios',
        caminho: 'relatorios/dashboard-usuarios',
        titulo: 'Dashboard Usuários',
        icone: 'grafico',
        componente: () => import('@/modules/relatorios/pages/DashboardUsuariosPagina.vue'),
        permissao: administrar,
      },
    ],
  },
  {
    id: 'configuracoes',
    titulo: 'Configurações',
    icone: 'configuracoes',
    telas: [
      {
        nome: 'configuracoes-sistema',
        caminho: 'configuracoes/sistema',
        titulo: 'Sistema',
        icone: 'configuracoes',
        componente: () => import('@/modules/configuracao/pages/SistemaPagina.vue'),
        permissao: administrar,
      },
    ],
  },
]

export const rotasAdministrativas: RouteRecordRaw[] = [
  ...atalhosMenu,
  ...gruposMenu.flatMap((grupo) => grupo.telas),
].flatMap((tela) =>
  [tela, ...(tela.internas ?? [])].map((rota) => ({
    path: rota.caminho,
    name: rota.nome,
    component: rota.componente,
    meta: { titulo: rota.titulo, permissao: tela.permissao, itemMenu: tela.nome },
  })),
)
