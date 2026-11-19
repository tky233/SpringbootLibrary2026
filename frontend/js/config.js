/* ============================================================
   前端配置：后端接口地址
   ------------------------------------------------------------
   1. 用 jar 内置的静态资源访问（http://IP:8080/app/）时，
      API_BASE 自动等于当前源；
   2. 前端独立部署在 Tomcat / Nginx（如 8081）时，
      自动访问同一主机名的 8080 端口；
   3. 也可通过 URL 参数 ?api=http://192.168.1.10:8080
      或 localStorage.setItem('library.apiBase', '...') 覆盖。
   ============================================================ */
(function () {
    const DEFAULT_PORT = '8080';
    const params = new URLSearchParams(window.location.search);
    let base = params.get('api') || window.localStorage.getItem('library.apiBase') || '';
    if (!base) {
        if (window.location.protocol === 'http:' || window.location.protocol === 'https:') {
            base = window.location.port === DEFAULT_PORT
                ? window.location.origin
                : window.location.protocol + '//' + window.location.hostname + ':' + DEFAULT_PORT;
        } else {
            base = 'http://localhost:' + DEFAULT_PORT;
        }
    }
    window.APP_CONFIG = {
        API_BASE: base.replace(/\/+$/, ''),
        PAGE_SIZE: 10,
        TOKEN_KEY: 'library.token',
        USER_KEY: 'library.user'
    };
})();