/* ============================================================
   作业四：悬浮 AI 助手（所有登录后的页面共用）
   ------------------------------------------------------------
   1. 右下角悬浮入口，点击弹出聊天窗口，7×24 小时在线；
   2. 对话走 /api/ai/chat，由后端基于「图书馆管理规则 + 图书信息表」回答；
   3. 每轮显示依据（命中的规则 / 图书）与相关度，可点赞点踩，便于优化；
   4. 会话保存在 sessionStorage，切页面不丢；多轮追问由后端结合上下文处理；
   5. 没有配置大模型密钥时自动使用本地语义引擎，页面会显示当前模式。
   ============================================================ */
(function () {
    if (window.AiAssistant && window.AiAssistant.__ready) {
        return;
    }
    if (typeof window.jQuery === 'undefined' || typeof getApi !== 'function') {
        return;
    }

    const SESSION_KEY = 'library.ai.session';
    const MESSAGE_KEY = 'library.ai.messages';
    const MAX_MESSAGES = 60;

    const state = {
        ready: false,
        open: false,
        busy: false,
        mode: '',
        remote: false,
        messages: [],
        sessionId: ''
    };

    const DEFAULT_CHIPS = [
        '图书馆几点开馆？',
        '一次能借几本书？',
        '书弄丢了怎么赔？',
        '自习座位需要预约吗？',
        '咖啡屋在哪里？',
        '《活着》在哪个书架？'
    ];

    function sessionId() {
        if (state.sessionId) {
            return state.sessionId;
        }
        let id = window.sessionStorage.getItem(SESSION_KEY);
        if (!id) {
            id = 'web-' + Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 8);
            window.sessionStorage.setItem(SESSION_KEY, id);
        }
        state.sessionId = id;
        return id;
    }

    function loadMessages() {
        try {
            const raw = window.sessionStorage.getItem(MESSAGE_KEY);
            state.messages = raw ? JSON.parse(raw) : [];
        } catch (e) {
            state.messages = [];
        }
        if (!Array.isArray(state.messages)) {
            state.messages = [];
        }
    }

    function saveMessages() {
        try {
            const list = state.messages.slice(-MAX_MESSAGES);
            window.sessionStorage.setItem(MESSAGE_KEY, JSON.stringify(list));
        } catch (e) {
            // 忽略存储异常
        }
    }

    function scrollBottom() {
        const $body = $('#aiBody');
        if ($body.length) {
            $body.scrollTop($body[0].scrollHeight);
        }
    }

    function sourcesHtml(sources) {
        if (!sources || sources.length === 0) {
            return '';
        }
        const items = sources.map(function (item) {
            const score = item.score === undefined || item.score === null
                ? '' : '（相关度 ' + Number(item.score).toFixed(2) + '）';
            return '<div class="item"><span>' + escapeHtml(item.type || '资料') + '</span>' +
                '<b>' + escapeHtml(item.title || '') + '</b>' +
                '<span>' + escapeHtml(score) + '</span></div>';
        }).join('');
        return '<div class="ai-sources">' +
            '<span class="toggle" data-count="' + sources.length + '">依据 ' + sources.length + ' 条 ▾</span>' +
            '<div class="list" style="display:none">' + items + '</div></div>';
    }

    function messageHtml(message) {
        const isMe = message.role === 'me';
        const meta = message.meta || {};
        let metaHtml = '';
        if (!isMe && (meta.mode || meta.usedAi !== undefined)) {
            const tags = [];
            if (meta.grounded === false) {
                tags.push('<span class="tag local">兜底回答</span>');
            } else if (meta.usedAi) {
                tags.push('<span class="tag">大模型生成</span>');
            } else if (meta.answerSource) {
                tags.push('<span class="tag local">' + escapeHtml(meta.answerSource) + '</span>');
            }
            if (meta.intent) {
                tags.push('<span class="tag local">' + escapeHtml(intentLabel(meta.intent)) + '</span>');
            }
            if (meta.logId) {
                tags.push('<button class="ai-fb" data-fb="LIKE" data-log="' + escapeHtml(meta.logId) + '" title="答得好">👍</button>');
                tags.push('<button class="ai-fb" data-fb="DISLIKE" data-log="' + escapeHtml(meta.logId) + '" title="答得不好">👎</button>');
            }
            metaHtml = '<div class="ai-meta">' + tags.join('') + '</div>';
        }
        return '<div class="ai-msg' + (isMe ? ' me' : '') + '" data-id="' + escapeHtml(message.id || '') + '">' +
            '<div class="ava">' + (isMe ? '🧑' : '🤖') + '</div>' +
            '<div class="ai-bubble">' +
            '<div class="text">' + formatText(message.text) + '</div>' +
            metaHtml + sourcesHtml(meta.sources) +
            '</div></div>';
    }

    function formatText(text) {
        return escapeHtml(text || '').replace(/\n/g, '<br>');
    }

    function intentLabel(intent) {
        const map = {
            BOOK: '图书查询',
            RULE: '规则咨询',
            CHAT: '打招呼',
            UNKNOWN: '未匹配'
        };
        return map[intent] || intent;
    }

    function renderAll() {
        const $body = $('#aiBody');
        if (!$body.length) {
            return;
        }
        if (state.messages.length === 0) {
            $body.html(welcomeHtml());
        } else {
            $body.html(state.messages.map(messageHtml).join(''));
        }
        bindSourceToggles();
        scrollBottom();
    }

    function welcomeHtml() {
        return '<div class="ai-msg"><div class="ava">🤖</div><div class="ai-bubble">' +
            '<div class="text">你好！我是图书馆 AI 助手，7×24 小时在线。<br>' +
            '我可以根据《图书馆管理规则》和馆藏图书信息，回答图书位置、借阅规则、赔偿标准、' +
            '座位与研讨间、咖啡屋等问题。没有相关信息时我会明确告诉你。</div>' +
            '<div class="ai-meta"><span class="tag">资料范围：规则文档 + 图书信息表</span></div>' +
            '</div></div>' +
            chipsHtml(DEFAULT_CHIPS);
    }

    function chipsHtml(chips) {
        if (!chips || chips.length === 0) {
            return '';
        }
        return '<div class="ai-chips">' + chips.map(function (chip) {
            return '<button type="button" data-chip="' + escapeHtml(chip) + '">' + escapeHtml(chip) + '</button>';
        }).join('') + '</div>';
    }

    function appendMessage(message) {
        state.messages.push(message);
        saveMessages();
    }

    function pushLocal(role, text, meta) {
        const message = {
            id: 'm-' + Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 6),
            role: role,
            text: text,
            meta: meta || {}
        };
        appendMessage(message);
        return message;
    }

    function showTyping() {
        const $body = $('#aiBody');
        if ($body.length) {
            $('<div class="ai-msg" id="aiTyping"><div class="ava">🤖</div>' +
                '<div class="ai-bubble"><span class="ai-typing"><i></i><i></i><i></i></span></div></div>')
                .appendTo($body);
            scrollBottom();
        }
    }

    function hideTyping() {
        $('#aiTyping').remove();
    }

    function renderLastAnswer(result) {
        const message = {
            id: 'm-' + Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 6),
            role: 'ai',
            text: result.answer,
            meta: {
                grounded: result.grounded,
                usedAi: result.usedAi,
                mode: result.mode,
                intent: result.intent,
                answerSource: result.answerSource,
                sources: result.sources || [],
                logId: result.logId,
                topScore: result.topScore
            }
        };
        appendMessage(message);
        hideTyping();
        const $body = $('#aiBody');
        if ($body.length) {
            $body.append(messageHtml(message));
            $body.append(chipsHtml(result.suggestions));
            bindSourceToggles();
            scrollBottom();
        }
        $('#aiInput').val('').trigger('input').focus();
    }

    function bindSourceToggles() {
        $('#aiBody .ai-sources .toggle').off('click.source').on('click.source', function () {
            const $toggle = $(this);
            const $list = $toggle.siblings('.list');
            const count = $toggle.data('count');
            const visible = $list.is(':visible');
            $list.toggle(!visible);
            $toggle.text(visible ? ('依据 ' + count + ' 条 ▾') : '收起依据 ▴');
        });
    }

    function bindFeedback() {
        $(document).off('click.aiFeedback').on('click.aiFeedback', '.ai-fb', function () {
            const $btn = $(this);
            const logId = $btn.data('log');
            const feedback = $btn.data('fb');
            if (!logId) {
                return;
            }
            postApi('ai/feedback', {logId: logId, feedback: feedback}).then(function (res) {
                $btn.closest('.ai-meta').find('.ai-fb').removeClass('active');
                $btn.addClass('active');
                toast(feedback === 'LIKE' ? '已记录：这个回答有帮助' : '已记录：我们会优化这个回答', true);
            }).catch(function () {
            });
        });
    }

    function send(text) {
        const question = (text || $('#aiInput').val() || '').trim();
        if (!question || state.busy) {
            return;
        }
        pushLocal('me', question);
        const $body = $('#aiBody');
        if ($body.length) {
            $body.find('.ai-chips').remove();
            $body.append(messageHtml(state.messages[state.messages.length - 1]));
        }
        $('#aiInput').val('').trigger('input');
        scrollBottom();
        showTyping();

        state.busy = true;
        $('#aiSend').prop('disabled', true);
        postApi('ai/chat', {sessionId: sessionId(), message: question}, AI_TIMEOUT).then(function (res) {
            renderLastAnswer(res.data || {});
        }).catch(function (error) {
            hideTyping();
            const reason = error && error.message ? error.message : '网络异常';
            pushLocal('ai', '抱歉，助手这次没有回答成功（' + reason + '）。' +
                '可以再试一次，或前往一楼人工服务台咨询。',
                {grounded: false, answerSource: '网络异常', intent: 'UNKNOWN'});
            $('#aiBody').append(messageHtml(state.messages[state.messages.length - 1]));
            scrollBottom();
        }).finally(function () {
            state.busy = false;
            $('#aiSend').prop('disabled', false);
        });
    }

    function openPanel(topic) {
        if (!state.ready) {
            return;
        }
        $('#aiPanel').addClass('open');
        $('#aiFab').addClass('hidden');
        state.open = true;
        if (topic) {
            $('#aiInput').val(topic).focus();
        } else {
            setTimeout(function () {
                $('#aiInput').focus();
            }, 120);
        }
        scrollBottom();
    }

    function closePanel() {
        $('#aiPanel').removeClass('open');
        $('#aiFab').removeClass('hidden');
        state.open = false;
    }

    function togglePanel() {
        if (state.open) {
            closePanel();
        } else {
            openPanel();
        }
    }

    function updateModeChip(status) {
        state.remote = !!(status && status.remoteReady);
        state.mode = status ? status.mode : '';
        const $chip = $('#aiModeChip');
        if ($chip.length) {
            $chip.text(state.remote ? '大模型' : '本地引擎')
                .attr('title', state.mode || 'AI 助手')
                .toggleClass('off', !state.remote);
        }
        const $sub = $('#aiHeadSub');
        if ($sub.length) {
            $sub.text(state.remote ? '大模型在线 · 依据馆内规则与馆藏作答' : '本地语义引擎 · 依据馆内规则与馆藏作答');
        }
    }

    function mount() {
        const html =
            '<button class="ai-fab" id="aiFab" type="button" title="AI 助手（7×24 小时）">' +
            '<span class="ico">🤖</span><span>AI 助手</span><span class="dot"></span></button>' +
            '<div class="ai-panel" id="aiPanel" role="dialog" aria-label="AI 助手">' +
            '<div class="ai-head">' +
            '<div class="avatar">🤖</div>' +
            '<div><div class="title">图书馆 AI 助手</div>' +
            '<div class="sub" id="aiHeadSub">正在连接…</div></div>' +
            '<span class="ai-mode-chip off" id="aiModeChip" style="margin-left:auto">AI 助手</span>' +
            '<button class="close" id="aiClose" type="button" title="关闭">✕</button>' +
            '</div>' +
            '<div class="ai-body" id="aiBody"></div>' +
            '<div class="ai-foot">' +
            '<div class="ai-input-row">' +
            '<textarea id="aiInput" rows="1" maxlength="300" placeholder="问我：图书在哪、能借几本、怎么赔偿……"></textarea>' +
            '<button class="ai-send" id="aiSend" type="button">发送</button>' +
            '</div>' +
            '<div class="ai-tip"><span>回答仅依据馆内规则与图书信息，未收录的内容会如实告知</span>' +
            '<span id="aiCost"></span></div>' +
            '</div></div>';

        $('body').append(html);
        renderAll();

        $('#aiFab').on('click', togglePanel);
        $('#aiClose').on('click', closePanel);
        $('#aiSend').on('click', function () {
            send();
        });
        $('#aiInput').on('keydown', function (event) {
            if (event.key === 'Enter' && !event.shiftKey) {
                event.preventDefault();
                send();
            }
        });
        $('#aiInput').on('input', function () {
            this.style.height = 'auto';
            this.style.height = Math.min(96, this.scrollHeight) + 'px';
        });
        $(document).on('keydown.aiEsc', function (event) {
            if (event.key === 'Escape' && state.open) {
                closePanel();
            }
        });
        $(document).on('click.aiChip', '#aiBody [data-chip]', function () {
            send($(this).data('chip'));
        });
        bindSourceToggles();
        bindFeedback();

        getApi('ai/status').then(function (res) {
            updateModeChip(res.data || {});
        }).catch(function () {
            updateModeChip(null);
        });

        state.ready = true;
    }

    function bootWhenLoggedIn() {
        if (!getToken()) {
            return;
        }
        loadMessages();
        sessionId();
        mount();
    }

    window.AiAssistant = {
        __ready: true,
        open: openPanel,
        close: closePanel,
        toggle: togglePanel,
        ask: function (text) {
            openPanel(text);
        },
        reset: function () {
            state.messages = [];
            window.sessionStorage.removeItem(MESSAGE_KEY);
            renderAll();
        }
    };

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', bootWhenLoggedIn);
    } else {
        bootWhenLoggedIn();
    }
})();