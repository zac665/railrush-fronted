<template>
  <footer class="site-footer">
    <div class="footer-content">
      <div class="footer-section">
        <h4>🚄 RailRush</h4>
        <p>快速查询 · 实时余票 · 安全支付</p>
        <p>让每一次出行更加便捷</p>
      </div>
      <div class="footer-section">
        <h4>快速链接</h4>
        <p><router-link to="/">首页</router-link></p>
        <p><router-link to="/user/orders">我的订单</router-link></p>
        <p><router-link to="/user/passengers">常用乘车人</router-link></p>
      </div>
      <div class="footer-section">
        <h4>帮助中心</h4>
        <p>购票指南</p>
        <p>退改签规则</p>
        <p>常见问题</p>
      </div>
      <div class="footer-section">
        <h4>联系我们</h4>
        <p>客服热线：12306</p>
        <p>服务时间：06:00 - 23:00</p>
        <p>邮箱：support@railrush.com</p>
      </div>
    </div>
    <div class="footer-bottom">
      <p>© 2026 RailRush 火车票预订系统 </p>
    </div>
  </footer>
</template>

<style scoped>
.site-footer {
  background: #2c3e50;
  color: #bdc3c7;
  padding: 40px 20px 20px;
  margin-top: 60px;
}
.footer-content {
  max-width: 1000px;
  margin: 0 auto;
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 30px;
}
.footer-section h4 {
  color: #ecf0f1;
  margin-bottom: 12px;
  font-size: 16px;
}
.footer-section p {
  font-size: 13px;
  line-height: 2;
  margin: 0;
}
.footer-section a {
  color: #bdc3c7;
  transition: color 0.2s;
}
.footer-section a:hover {
  color: #409eff;
}
.footer-bottom {
  text-align: center;
  margin-top: 30px;
  padding-top: 20px;
  border-top: 1px solid #3d5066;
  font-size: 12px;
  color: #7f8c8d;
}
@media (max-width: 768px) {
  .footer-content { grid-template-columns: repeat(2, 1fr); }
}
</style>
