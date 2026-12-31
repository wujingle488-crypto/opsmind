# OpsMind —— 基于多智能体与 RAG 的智能 IT 运维工单管理系统

> 毕业实习项目实训成果物 · 第 X 组

员工用自然语言描述电脑/软件故障，系统通过 **RAG 检索企业知识库 + Agent 工具调用** 自动分析故障、给出解决方案，
用户未解决时自动把对话整理成工单、按技能与负载智能派单，运维处理完成后由 **知识总结 Agent** 沉淀为新知识，
经管理员审核后再次进入知识库，形成「问答 → 工单 → 沉淀 → 再问答」的完整业务闭环。

---

## 一、技术栈

| 分层 | 选型 |
|---|---|
| 前端 | Vue 3 + Vite + Element Plus + ECharts + markdown-it |
| 后端 | Spring Boot 3.3 + Java 17 + MyBatis-Plus + Sa-Token |
| AI | LangChain4j 0.35（流式对话、Tool Calling、Embedding、向量检索） |
| 大模型 | DeepSeek / 通义千问 等 OpenAI 兼容接口 |
| 向量化 | 通义 text-embedding-v3 / BGE-M3（可配置），离线时使用本地哈希向量 |
| 向量库 | Qdrant（可切换内存实现） |
| 数据库 | MySQL 8（本地演示可用 H2） |
| 文档解析 | PDFBox + POI（PDF / Word / Markdown / TXT） |
| 实时输出 | SSE（`text/event-stream`） |
| 接口文档 | Knife4j / OpenAPI 3 |

## 二、目录结构

```
opsmind
├── backend                      Spring Boot 后端
│   ├── src/main/java/com/opsmind
│   │   ├── auth                 用户、登录、权限（Sa-Token）
│   │   ├── ticket               工单业务、状态机、智能派单
│   │   ├── knowledge            文档解析、分块、向量化、RAG 检索、知识审核
│   │   ├── ai                   Agent 调度、SSE 流式对话、工具调用、知识总结
│   │   ├── stats                数据看板统计
│   │   └── common               统一响应、异常、配置、枚举
│   └── src/main/resources
│       ├── db                   schema.sql / data.sql（MySQL）、schema-h2.sql
│       ├── kb                   内置模拟企业资料（启动自动入库）
│       └── application*.yml     配置（mysql / dev 两套 profile）
├── frontend                     Vue 3 前端
├── docker                       docker-compose.yml（MySQL + Qdrant）
└── README.md
```

## 三、快速启动

### 方式一：免安装演示模式（H2 + 内存向量库，推荐答辩现场使用）

```bash
# 后端（需要 JDK 17）
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=dev

# 前端（需要 Node 18+）
cd frontend
npm install
npm run dev
```

打开 http://localhost:5173 ，使用 `admin / 123456` 登录。

### 方式二：完整环境（MySQL + Qdrant）

```bash
# 1. 启动依赖
cd docker
docker compose up -d

# 2. 启动后端（默认 mysql profile）
cd ../backend
mvn spring-boot:run

# 3. 启动前端
cd ../frontend
npm install && npm run dev
```

### 接入真实大模型（可选）

设置环境变量后重启后端即可，未配置时自动降级为本地规则引擎，系统依然可以完整演示：

```bash
# Windows PowerShell
$env:DEEPSEEK_API_KEY="sk-xxxx"

# Linux / macOS
export DEEPSEEK_API_KEY="sk-xxxx"
```

向量模型可改为远程 Embedding（`application.yml` 中 `opsmind.ai.embedding-provider: openai`）。

### 检索参数（`application.yml` → `opsmind.rag`）

| 参数 | 默认值 | 说明 |
|---|---|---|
| `top-k` | 4 | 最终交给大模型的片段数 |
| `recall-k` | 10 | 粗排召回条数，召回后由大模型精排 |
| `rerank` | true | 是否启用大模型重排序；未配置 API Key 时自动跳过 |
| `min-score` | 0.15 | 最低相似度阈值，离线哈希向量用 0.15，接入真实 Embedding 建议 0.5 |
| `chunk-size` / `chunk-overlap` | 500 / 80 | 分块大小与相邻块重叠字数 |

## 四、演示账号

| 账号 | 密码 | 角色 | 说明 |
|---|---|---|---|
| admin | 123456 | 管理员 | 派单、审核知识、用户管理、看板 |
| zhangwei | 123456 | 运维人员 | 网络运维组，处理网络类工单 |
| lijing | 123456 | 运维人员 | 桌面运维组，处理打印机/软件/账号类工单 |
| wangxm | 123456 | 普通用户 | 报障、评价、AI 对话 |

## 五、核心接口

| 模块 | 方法与路径 | 说明 |
|---|---|---|
| 认证 | POST `/api/auth/login` | 登录，返回 token |
| 对话 | POST `/api/chat/stream` | SSE 流式对话（Agent 执行过程 + 回答 + 引用来源） |
| 对话 | POST `/api/chat/sessions/{id}/transfer` | 未解决转人工：自动建单并智能派单 |
| 工单 | GET `/api/tickets` | 分页查询（按角色数据隔离） |
| 工单 | POST `/api/tickets` | 创建工单 |
| 工单 | POST `/api/tickets/analyze` | 上传故障描述文件/截图，AI 识别后返回工单草稿 |
| 工单 | GET `/api/tickets/{id}/attachment` | 预览或下载工单附件 |
| 工单 | POST `/api/tickets/{id}/auto-assign` | 智能派单 |
| 工单 | POST `/api/tickets/{id}/summarize` | 知识总结 Agent 生成知识草稿 |
| 知识库 | POST `/api/knowledge/upload` | 上传文档并自动向量化 |
| 知识库 | GET `/api/knowledge/search?q=` | 语义检索（RAG 效果调试） |
| 统计 | GET `/api/stats/dashboard` | 数据看板聚合数据 |

完整接口文档：启动后端后访问 http://localhost:8080/doc.html

## 六、关键设计说明

1. **Agent 执行过程可解释**：意图识别 → 故障分类 → 知识检索 → 历史工单召回 → 生成方案，
   每一步通过 SSE 推送到前端并落库（`agent_step` 表），答辩时可展示完整链路。
2. **工具调用（Tool Calling）**：`TicketAgentTools` 暴露 `searchKnowledge`、`searchSimilarTickets`、
   `getMyTickets`、`getTicketStatus`、`createTicket` 等工具，由大模型自主决定调用。
3. **RAG 双层保障**：远程 Embedding + Qdrant 为正式方案；本地哈希向量 + 内存向量库为离线兜底，
   两条链路共用同一套分块、检索、引用展示逻辑。
4. **工单状态机**：`PENDING → ASSIGNED → RESOLVED → CLOSED`，非法流转在 Service 层直接拒绝，
   所有流转写入 `ticket_record`，形成可追溯的操作链路。
5. **知识闭环**：工单解决后由知识总结 Agent 生成草稿（`REVIEWING`），管理员审核通过才向量化入库，
   保证 AI 沉淀内容的质量可控。
6. **附件识别建单**：新建工单时可上传故障描述文件（PDF / Word / TXT / Markdown）或故障截图，
   文档经解析后由大模型抽取标题、故障类型、优先级与描述并回填表单，**仍需用户确认后才提交**；
   未配置大模型时按关键词规则兜底，配置视觉模型后截图同样可识别。附件保存在 `data/ticket`，
   工单详情页可直接预览截图或下载原文件。
