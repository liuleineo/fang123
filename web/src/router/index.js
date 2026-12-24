import { createRouter, createWebHistory } from 'vue-router'
import WebLayout from '@/layouts/WebLayout.vue'

const routes = [
  {
    path: '/',
    component: WebLayout,
    children: [
      {
        path: '',
        name: 'Home',
        component: () => import('@/views/Home.vue'),
        meta: { title: '首页' }
      },
      {
        path: 'login',
        name: 'Login',
        component: () => import('@/views/Login.vue'),
        meta: { title: '登录' }
      },
      {
        path: 'register',
        name: 'Register',
        component: () => import('@/views/Register.vue'),
        meta: { title: '注册' }
      },
      {
        path: 'profile',
        name: 'Profile',
        component: () => import('@/views/Profile.vue'),
        meta: { title: '个人中心', requiresAuth: true }
      },
      {
        path: 'customers',
        name: 'Customers',
        component: () => import('@/views/Customers.vue'),
        meta: { title: '我的客户', requiresAuth: true }
      },
      {
        path: 'tasks',
        name: 'Tasks',
        component: () => import('@/views/Tasks.vue'),
        meta: { title: '任务中心' }
      },
      {
        path: 'tasks/:id',
        name: 'TaskDetail',
        component: () => import('@/views/TaskDetail.vue'),
        meta: { title: '任务详情', requiresAuth: true }
      },
      {
        path: 'my-tasks',
        name: 'MyTasks',
        component: () => import('@/views/MyTasks.vue'),
        meta: { title: '我的任务', requiresAuth: true }
      },
      {
        path: 'member',
        name: 'Member',
        component: () => import('@/views/Member.vue'),
        meta: { title: '会员中心', requiresAuth: true }
      },
      {
        path: 'xinpan',
        name: 'Xinpan',
        component: () => import('@/views/Xinpan.vue'),
        meta: { title: '新盘' }
      },
      {
        path: 'xinpanlist',
        name: 'XinpanList',
        component: () => import('@/views/XinpanList.vue'),
        meta: { title: '新盘信息' }
      },
      {
        path: 'map',
        name: 'MapSearch',
        component: () => import('@/views/MapSearch.vue'),
        meta: { title: '地图找房' }
      },
      {
        path: 'tupai-map',
        name: 'TupaiMap',
        component: () => import('@/views/TupaiMap.vue'),
        meta: { title: '土拍地图' }
      },
      {
        path: 'school-map',
        name: 'SchoolMap',
        component: () => import('@/views/SchoolMap.vue'),
        meta: { title: '学校地图' }
      },
      {
        path: 'loupan/:id',
        name: 'LoupanDetail',
        component: () => import('@/views/LoupanDetail.vue'),
        meta: { title: '楼盘详情' }
      },
      {
        path: 'loupan/:id/info',
        name: 'LoupanInfo',
        component: () => import('@/views/LoupanInfo.vue'),
        meta: { title: '楼盘信息' }
      },
      {
        path: 'loupan/:id/media',
        name: 'LoupanMedia',
        component: () => import('@/views/LoupanSubPage.vue'),
        meta: { title: '楼盘图库' }
      },
      {
        path: 'loupan/:id/huxing',
        name: 'LoupanHuxing',
        component: () => import('@/views/LoupanSubPage.vue'),
        meta: { title: '楼盘户型' }
      },
      {
        path: 'loupan/:id/yfyj',
        name: 'LoupanYfyj',
        component: () => import('@/views/LoupanSubPage.vue'),
        meta: { title: '一房一价' }
      },
      {
        path: 'loupan/:id/3d',
        name: 'Loupan3d',
        component: () => import('@/views/Loupan3d.vue'),
        meta: { title: '3D 沙盘' }
      },
      {
        path: 'loupan/:id/dynamic',
        name: 'LoupanDynamic',
        component: () => import('@/views/LoupanSubPage.vue'),
        meta: { title: '楼盘动态' }
      },
      {
        path: 'loupan/:id/real-deal',
        name: 'LoupanRealDeal',
        component: () => import('@/views/LoupanSubPage.vue'),
        meta: { title: '真实成交', requiresAuth: true }
      },
      {
        path: 'ershoufang',
        name: 'ErShouFang',
        component: () => import('@/views/ErShouFang.vue'),
        meta: { title: '二手房' }
      }
    ]
  },
  {
    // 客户跟进信息流：全屏独立页面（不使用 WebLayout，避免顶部导航占位）
    path: '/customer-feed',
    name: 'CustomerFeed',
    component: () => import('@/views/CustomerFeed.vue'),
    meta: { title: '客户跟进', requiresAuth: true }
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'NotFound',
    component: () => import('@/views/NotFound.vue'),
    meta: { title: '404' }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior() {
    return { top: 0 }
  }
})

router.beforeEach((to, from, next) => {
  document.title = to.meta.title ? `${to.meta.title} - 杭房一二三` : '杭房一二三'
  if (to.meta.requiresAuth && !localStorage.getItem('token')) {
    next('/login')
  } else {
    next()
  }
})

export default router
