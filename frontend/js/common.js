/* ============================================================
   SpringbootLibrary2026 —— 前端公共脚本
   jQuery 处理 DOM、Axios 请求接口、Vue 负责页面数据绑定
   前后端分离：所有数据通过 /api/** 获取，登录态使用 Token
   ============================================================ */

const API_BASE = window.APP_CONFIG.API_BASE;
const API_PREFIX = API_BASE + '/api';
const TOKEN_KEY = window.APP_CONFIG.TOKEN_KEY;
const USER_KEY = window.APP_CONFIG.USER_KEY;

/* ---------------- Token 存取 ---------------- */
function getToken() {
    return window.localStorage.getItem(TOKEN_KEY) || '';
}

function setToken(token) {
    window.localStorage.setItem(TOKEN_KEY, token || '');
}

function clearToken() {
    window.localStorage.removeItem(TOKEN_KEY);
    window.localStorage.removeItem(USER_KEY);
}

/* ---------------- Axios 实例 ---------------- */
const http = axios.create({timeout: 30000});

http.interceptors.request.use(function (config) {
    const token = getToken();
    if (token) {
        config.headers['Authorization'] = 'Bearer ' + token;
    }
    return config;
});

http.interceptors.response.use(function (response) {
    const body = response.data;
    if (body && body.success === true) {
        return body;
    }
    const msg = (body && body.msg) ? body.msg : '操作失败';
    toast(msg, false);
    return Promise.reject(new Error(msg));
}, function (error) {
    const status = error.response ? error.response.status : 0;
    const body = error.response ? error.response.data : null;
    if (status === 401) {
        clearToken();
        toast('登录已失效，请重新登录', false);
        setTimeout(function () {
            window.location.href = 'index.html';
        }, 600);
        return Promise.reject(new Error('未登录'));
    }
    if (status === 403) {
        const msg403 = (body && body.msg) ? body.msg : '当前角色没有该操作权限';
        toast(msg403, false);
        return Promise.reject(new Error(msg403));
    }
    const msg = (body && body.msg) ? body.msg : ('请求失败：' + (error.message || '网络异常'));
    toast(msg, false);
    return Promise.reject(new Error(msg));
});

/* ---------------- 请求封装 ---------------- */
function getApi(path, params, config) {
    return http.get(API_PREFIX + '/' + path, Object.assign({params: params || {}}, config || {}));
}

/* 大模型接口耗时较长（语义检索 + 生成），单独放宽超时时间 */
const AI_TIMEOUT = {timeout: 120000};

function postApi(path, data, config) {
    return http.post(API_PREFIX + '/' + path, data || {}, config || {});
}

function postFormApi(path, formData) {
    return http.post(API_PREFIX + '/' + path, formData, {
        headers: {'Content-Type': 'multipart/form-data'}
    });
}

function putFormApi(path, formData) {
    return http.put(API_PREFIX + '/' + path, formData, {
        headers: {'Content-Type': 'multipart/form-data'}
    });
}

function deleteApi(path) {
    return http.delete(API_PREFIX + '/' + path);
}

/* ---------------- 轻提示 ---------------- */
function toast(message, ok) {
    let wrap = $('#toastWrap');
    if (wrap.length === 0) {
        wrap = $('<div id="toastWrap" class="toast-wrap"></div>').appendTo('body');
    }
    const $item = $('<div class="toast"></div>')
        .addClass(ok ? 'ok' : 'err')
        .text(message)
        .appendTo(wrap);
    setTimeout(function () {
        $item.fadeOut(200, function () {
            $(this).remove();
        });
    }, ok ? 2400 : 4000);
}

/* ---------------- 工具方法 ---------------- */
function fmt(value) {
    if (value === null || value === undefined || value === '') {
        return '—';
    }
    let text = String(value).replace('T', ' ');
    if (text.length > 19) {
        text = text.substring(0, 19);
    }
    return text;
}

function fmtDate(value) {
    if (!value) {
        return '—';
    }
    return String(value).substring(0, 10);
}

function money(value) {
    if (value === null || value === undefined || value === '') {
        return '—';
    }
    return Number(value).toFixed(2);
}

function escapeHtml(text) {
    if (text === null || text === undefined) {
        return '';
    }
    return String(text)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

function shortText(text, length) {
    if (!text) {
        return '';
    }
    return text.length > length ? text.substring(0, length) + '...' : text;
}

function shortId(id) {
    return id ? id.substring(0, 8) + '...' : '';
}

function imageUrl(url) {
    if (!url) {
        return '';
    }
    if (/^https?:\/\//.test(url)) {
        return url;
    }
    return API_BASE + url;
}

function roleBadge(role) {
    const map = {'管理员': 'badge-red', '操作员': 'badge-blue', '教师': 'badge-orange', '学生': 'badge-green'};
    return map[role] || 'badge-gray';
}

function statusBadge(status) {
    const map = {
        '正常': 'badge-green', '已废弃': 'badge-gray',
        '未还': 'badge-orange', '已还': 'badge-blue', '超期': 'badge-red',
        '待审核': 'badge-orange', '已通过': 'badge-green', '已驳回': 'badge-red',
        '等待中': 'badge-orange', '已通知': 'badge-purple', '已完成': 'badge-green', '已取消': 'badge-gray',
        '成功': 'badge-green', '失败': 'badge-red'
    };
    return map[status] || 'badge-gray';
}

function roleExtra(me) {
    if (!me) {
        return '';
    }
    if (me.role === '管理员') {
        return '权限等级：' + (me.permissionLevel || '—') + '　入职时间：' + fmtDate(me.entryTime);
    }
    if (me.role === '操作员') {
        return '负责区域：' + (me.area || '—') + '　职务：' + (me.duty || '—');
    }
    if (me.role === '教师') {
        return '学院：' + (me.college || '—') + '　职称：' + (me.title || '—');
    }
    if (me.role === '学生') {
        return '年级：' + (me.grade || '—') + '　学院：' + (me.college || '—');
    }
    return '';
}

/* ---------------- 登录状态 ---------------- */
let currentUser = null;

function loadMe(force) {
    if (currentUser && !force) {
        return Promise.resolve(currentUser);
    }
    return getApi('auth/me').then(function (res) {
        currentUser = res.data;
        window.localStorage.setItem(USER_KEY, JSON.stringify(currentUser));
        return currentUser;
    });
}

function currentMe() {
    return currentUser;
}

function can(permission) {
    return !!currentUser && currentUser.permissions.indexOf(permission) !== -1;
}

function canAny(permissions) {
    return !!currentUser && permissions.some(function (p) {
        return currentUser.permissions.indexOf(p) !== -1;
    });
}

function logout() {
    const done = function () {
        clearToken();
        window.location.href = 'index.html';
    };
    postApi('auth/logout').then(done).catch(done);
}

/* ---------------- 图片大图查看 ---------------- */
function openLightbox(url) {
    if (!url) {
        return;
    }
    const $mask = $('<div class="lightbox"><img alt="预览"></div>');
    $mask.find('img').attr('src', imageUrl(url));
    $mask.on('click', function () {
        $mask.remove();
    });
    $(document).one('keydown.lightbox', function (e) {
        if (e.key === 'Escape') {
            $mask.remove();
        }
    });
    $('body').append($mask);
}

/* ---------------- 顶部导航 ---------------- */
const NAV_ITEMS = [
    {key: 'home', label: '首页', url: 'home.html'},
    {key: 'aiSearch', label: '智能搜索', url: 'aiSearch.html', perms: ['ai:search']},
    {key: 'rules', label: '图书馆规则', url: 'rules.html', perms: ['ai:rules']},
    {key: 'books', label: '图书', url: 'books.html', perms: ['book:list', 'book:add']},
    {key: 'borrow', label: '借书', url: 'borrow.html', perms: ['borrow']},
    {key: 'return', label: '还书', url: 'return.html', perms: ['return']},
    {key: 'myLoans', label: '我的借阅', url: 'myLoans.html', perms: ['myLoans']},
    {key: 'reservations', label: '我的预约', url: 'reservations.html?tab=mine', perms: ['myReservations']},
    {key: 'notifications', label: '消息', url: 'notifications.html'},
    {key: 'users', label: '用户查询', url: 'users.html', perms: ['user:query'], more: true},
    {key: 'loanQuery', label: '借阅查询', url: 'loanQuery.html', perms: ['loan:query'], more: true},
    {key: 'stats', label: '数据统计', url: 'stats.html', perms: ['stats'], more: true},
    {key: 'review', label: '审阅推荐', url: 'review.html', perms: ['review'], more: true},
    {key: 'recommend', label: '推荐图书', url: 'recommend.html', perms: ['recommend'], more: true},
    {key: 'reservationsAll', label: '预约记录', url: 'reservations.html?tab=all', perms: ['reservation:manage'], more: true},
    {key: 'logs', label: '操作日志', url: 'logs.html', perms: ['log:query'], more: true}
];

function renderTopbar(me, activeKey) {
    const primary = [];
    const more = [];
    NAV_ITEMS.forEach(function (item) {
        if (item.perms && !canAny(item.perms)) {
            return;
        }
        const cls = item.key === activeKey ? 'active' : '';
        const html = '<a class="' + cls + '" href="' + item.url + '">' + item.label + '</a>';
        (item.more ? more : primary).push(html);
    });

    let moreHtml = '';
    if (more.length > 0) {
        moreHtml = '<div class="nav-dropdown" id="navMore">' +
            '<a class="' + (more.some(function (html) {
                return html.indexOf('class="active"') >= 0;
            }) ? 'active' : '') + '">更多 ▾</a>' +
            '<div class="nav-dropdown-menu">' + more.join('') + '</div></div>';
    }

    const html =
        '<div class="brand"><span class="logo">📚</span><span>图书馆管理系统</span></div>' +
        '<div class="nav">' + primary.join('') + moreHtml + '</div>' +
        '<div class="user">' +
        '<div class="bell" id="btnBell" title="消息中心">' +
        '<svg viewBox="0 0 24 24" width="19" height="19" fill="none" stroke="currentColor" ' +
        'stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round">' +
        '<path d="M18 8a6 6 0 0 0-12 0c0 7-3 9-3 9h18s-3-2-3-9"></path>' +
        '<path d="M13.73 21a2 2 0 0 1-3.46 0"></path></svg>' +
        '<span class="dot" id="unreadDot"></span></div>' +
        '<span class="avatar">' + escapeHtml((me.name || '?').substring(0, 1)) + '</span>' +
        '<span class="name">' + escapeHtml(me.name) + '（' + escapeHtml(me.role) + '）</span>' +
        '<button class="btn btn-sm" id="btnLogout" type="button">退出</button>' +
        '</div>';
    $('#appTopbar').addClass('topbar').html(html);
    $('#btnLogout').on('click', logout);
    $('#btnBell').on('click', function () {
        window.location.href = 'notifications.html';
    });
    const $more = $('#navMore');
    $more.find('> a').on('click', function (e) {
        e.stopPropagation();
        $more.toggleClass('open');
    });
    $(document).on('click.navMore', function () {
        $more.removeClass('open');
    });
}

/* ---------------- 站内消息推送 ---------------- */
let notificationSource = null;
let pollTimer = null;
let unreadCount = 0;

function refreshUnread() {
    if (!getToken()) {
        return;
    }
    getApi('notifications/unreadCount').then(function (res) {
        unreadCount = res.data.count || 0;
        const $dot = $('#unreadDot');
        $dot.text(unreadCount > 99 ? '99+' : (unreadCount > 0 ? unreadCount : ''));
    }).catch(function () {
    });
}

function startNotificationStream() {
    if (!getToken()) {
        return;
    }
    refreshUnread();
    if (pollTimer) {
        clearInterval(pollTimer);
    }
    pollTimer = setInterval(refreshUnread, 30000);

    if (window.EventSource) {
        try {
            notificationSource = new EventSource(
                API_BASE + '/api/notifications/stream?token=' + encodeURIComponent(getToken()));
            notificationSource.addEventListener('notification', function (event) {
                let data = {};
                try {
                    data = JSON.parse(event.data);
                } catch (e) {
                    return;
                }
                toast((data.title || '新消息') + '：' + (data.content || ''), true);
                refreshUnread();
                $(document).trigger('library:notification', [data]);
            });
            notificationSource.onerror = function () {
                // EventSource 自带重连；这里只做提示，轮询仍然生效
            };
        } catch (e) {
            // 忽略，轮询兜底
        }
    }
}

/* ---------------- 页面初始化 ---------------- */
/**
 * @param {Object} options {active, permission, permissions}
 */
function initPage(options) {
    const opts = options || {};
    if (!getToken()) {
        window.location.href = 'index.html';
        return Promise.reject(new Error('未登录'));
    }
    return loadMe().then(function (me) {
        renderTopbar(me, opts.active);
        startNotificationStream();
        let allowed = true;
        if (opts.permission) {
            allowed = can(opts.permission);
        }
        if (opts.permissions) {
            allowed = canAny(opts.permissions);
        }
        if (!allowed) {
            toast('当前角色（' + me.role + '）没有访问该功能的权限', false);
            setTimeout(function () {
                window.location.href = 'home.html';
            }, 1200);
            return Promise.reject(new Error('no permission'));
        }
        return me;
    });
}

/* ---------------- 登录页专用 ---------------- */
function saveLogin(result) {
    setToken(result.token);
    currentUser = result.user;
    window.localStorage.setItem(USER_KEY, JSON.stringify(result.user));
}

/* ---------------- Vue 分页组件 ---------------- */
const PagerComponent = {
    name: 'pager',
    props: {
        page: {type: Number, default: 1},
        size: {type: Number, default: 10},
        total: {type: Number, default: 0},
        pages: {type: Number, default: 0}
    },
    computed: {
        pageList: function () {
            const pages = this.pages || 0;
            if (pages <= 1) {
                return pages === 1 ? [1] : [];
            }
            const current = this.page;
            let start = Math.max(1, current - 3);
            let end = Math.min(pages, start + 6);
            start = Math.max(1, end - 6);
            const list = [];
            for (let i = start; i <= end; i++) {
                list.push(i);
            }
            return list;
        }
    },
    methods: {
        go: function (page) {
            if (page < 1 || page > (this.pages || 1) || page === this.page) {
                return;
            }
            this.$emit('change', page, this.size);
        },
        changeSize: function (event) {
            const size = Number(event.target.value) || 10;
            this.$emit('change', 1, size);
        }
    },
    template: `
        <div class="pager">
            <div class="total">共 <b>{{ total }}</b> 条，第 {{ page }} / {{ pages || 1 }} 页</div>
            <div class="pages">
                <button type="button" :disabled="page <= 1" @click="go(1)">首页</button>
                <button type="button" :disabled="page <= 1" @click="go(page - 1)">上一页</button>
                <button type="button" v-for="p in pageList" :key="p" :class="{active: p === page}"
                        @click="go(p)">{{ p }}</button>
                <button type="button" :disabled="page >= pages" @click="go(page + 1)">下一页</button>
                <button type="button" :disabled="page >= pages" @click="go(pages)">末页</button>
            </div>
            <div>
                每页
                <select :value="size" @change="changeSize">
                    <option value="10">10</option>
                    <option value="20">20</option>
                    <option value="50">50</option>
                </select>
                条
            </div>
        </div>`
};

/** 创建带公共组件的 Vue 应用 */
function createLibraryApp(options) {
    const app = Vue.createApp(options);
    app.component('pager', PagerComponent);
    return app;
}

/* ---------------- 全局错误兜底 ---------------- */
window.addEventListener('unhandledrejection', function (event) {
    // 拦截器已经提示过，这里只阻止控制台报「未处理」的噪音
    if (event && event.reason) {
        event.preventDefault();
    }
});