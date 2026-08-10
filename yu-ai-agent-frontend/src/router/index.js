import { createRouter, createWebHistory } from 'vue-router'
import Home from '../views/Home.vue'
import LoveApp from '../views/LoveApp.vue'
import ManusApp from '../views/ManusApp.vue'
import VisionChat from '../views/VisionChat.vue'
import SuperAgent from '../views/SuperAgent.vue'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', name: 'home', component: Home },
    { path: '/love-app', name: 'love-app', component: LoveApp },
    { path: '/manus', name: 'manus', component: ManusApp },
    { path: '/vision-chat', name: 'vision-chat', component: VisionChat },
    { path: '/super-agent', name: 'super-agent', component: SuperAgent },
  ],
})

export default router
