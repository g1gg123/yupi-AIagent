<template>

  <div class="home">

    <header class="home-header">

      <p class="eyebrow">YU AI AGENT</p>

      <h1>选择一个应用开始</h1>

      <p class="sub">四个基于大模型的 AI 应用。</p>

    </header>



    <div class="apps">

      <router-link to="/love-app" class="app-card love">

        <span class="app-no">01</span>

        <h2>AI 恋爱大师</h2>

        <p>情感困扰、恋爱咨询，和 AI 恋爱大师聊聊你的问题。</p>

        <span class="enter">进入应用 →</span>

      </router-link>



      <router-link to="/manus" class="app-card manus">

        <span class="app-no">02</span>

        <h2>AI 超级智能体</h2>

        <p>拥有工具调用能力的通用智能体，帮你拆解并完成复杂任务。</p>

        <span class="enter">进入应用 →</span>

      </router-link>



      <router-link to="/vision-chat" class="app-card vision">

        <span class="app-no">03</span>

        <h2>AI 识图助手</h2>

        <p>上传图片或输入图片描述，让 AI 多模态模型帮你理解图片内容。</p>

        <span class="enter">进入应用 →</span>

      </router-link>


      <router-link to="/super-agent" class="app-card super">

        <span class="app-no">04</span>

        <h2>AI 规划智能体</h2>

        <p>先规划再执行的超级智能体，展示完整计划、步骤状态与汇总结果。</p>

        <span class="enter">进入应用 →</span>

      </router-link>

    </div>

  </div>

</template>



<style scoped>

.home {

  max-width: 880px;

  margin: 0 auto;

  padding: 72px 24px 96px;

}



.home-header .eyebrow {

  margin: 0 0 12px;

  font-size: 12px;

  letter-spacing: 0.3em;

  color: var(--accent);

  font-weight: 600;

}



.home-header h1 {

  margin: 0;

  font-size: 40px;

  font-weight: 700;

  letter-spacing: -0.01em;

}



.home-header .sub {

  margin: 12px 0 0;

  color: var(--ink-soft);

  font-size: 15px;

}



.apps {

  margin-top: 48px;

  display: grid;

  grid-template-columns: repeat(auto-fit, minmax(300px, 1fr));

  gap: 24px;

}



.app-card {

  display: block;

  text-decoration: none;

  color: inherit;

  background: #fff;

  border: 1px solid var(--line);

  padding: 32px 28px 28px;

  border-radius: 12px;

  transition: border-color 0.2s ease, transform 0.2s ease;

}



.app-card:hover {

  border-color: var(--accent);

  transform: translateY(-2px);

}



.app-no {

  font-size: 13px;

  font-weight: 600;

  color: var(--accent);

  letter-spacing: 0.15em;

}



.app-card.manus .app-no {

  color: #1f6f6b;

}



.app-card.manus:hover {

  border-color: #1f6f6b;

}



.app-card.vision .app-no {

  color: #7c3aed;

}



.app-card.vision:hover {

  border-color: #7c3aed;

}



.app-card.vision .enter {

  border-bottom-color: #7c3aed;

}



.app-card h2 {

  margin: 14px 0 10px;

  font-size: 24px;

}



.app-card p {

  margin: 0;

  color: var(--ink-soft);

  font-size: 14px;

  line-height: 1.7;

  min-height: 48px;

}



.enter {

  display: inline-block;

  margin-top: 20px;

  font-size: 14px;

  font-weight: 600;

  color: var(--ink);

  border-bottom: 2px solid var(--accent);

  padding-bottom: 2px;

}



.app-card.manus .enter {

  border-bottom-color: #1f6f6b;

}



.app-card.super .app-no {

  color: #2d6a4f;

}



.app-card.super:hover {

  border-color: #2d6a4f;

}



.app-card.super .enter {

  border-bottom-color: #2d6a4f;

}
</style>

