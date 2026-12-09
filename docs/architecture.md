# 架构与目录结构

## 1. 仓库与分支

```text
main
    源码、Gradle 构建、GitHub Actions

NEI
    发行分支（orphan），只放 NEI 版本 jar
    1.0/NEI-1.7.10-GTNH-flypy-1.0.0.jar
```

- `main` 不提交构建产物；
- `NEI` 分支专门放 NEI 发行文件；
- GitHub Releases 也会发布同样的主 jar，`pre-latest` 是预发布，`v*` tag 是正式发布。

## 2. 根目录文件

```text
build.gradle.kts        构建入口，版本号与产物名
dependencies.gradle     GTNH 构建依赖
repositories.gradle     Maven 仓库
settings.gradle.kts     Gradle 项目名与插件
gradle.properties       mod 名称、modid、构建开关
gradlew / gradlew.bat   Gradle Wrapper
gtnhShared/             Spotless 配置
scripts/                字表生成脚本
src/                    源码与资源
LICENSE                 GPL-3.0
README.md               项目说明
docs/                   本文档
```

以下文件已移除：

- `CODEOWNERS`：原上游管理员规则，fork 不需要；
- `jitpack.yml`：当前不通过 JitPack 发布；
- `libs/journeymap-...jar`：依赖已注释，未使用。

## 3. 源码分层

```text
src/main/java/com/asdflj/nech
├── core/                    平台无关核心
│   ├── SearchEngine.java    通用匹配接口
│   ├── SearchOptions.java   键盘 / 模糊音 / 形码开关
│   ├── FuzzyFlag.java        模糊音枚举
│   ├── PinInLoader.java      PinIn 字典加载 + 扩展字符
│   ├── ShapeMatcher.java    双拼/形码/反引号匹配
│   ├── CoreMatchEngine.java PinIn + 键盘 + 模糊音 + 形码
│   ├── mixins/              Mixin 实现
│   └── transform/           ASM 转换器
├── platform/nei/            NEI 适配层
│   ├── NEIConfig.java       注册 NEI 搜索 Provider
│   ├── NechSearchParserProvider.java
│   └── NechTooltipSearchParserProvider.java
├── utils/                   搜索公共逻辑
│   ├── Match.java           Lua 中间件 / 缓存 / 高亮 / 适配
│   ├── PinInPlugin.java     Lua 中间件装配
│   ├── LuaPlugin.java       Lua 加载与调用
│   ├── Profiler.java        性能分析
│   └── ...
├── proxy/                   Forge 代理
├── NechConfig.java          cfg 读取/写入/热重载
├── NechCommand.java         /nech 配置/调试命令
└── NeverEnoughCharacters.java 模组入口
```

> 当前是单 Gradle 模块内的“core / platform / utils”分层，还没有拆成多个 Gradle 子模块。  
> 目标是让 `core` 不依赖 Minecraft/NEI，平台适配只放在 `platform/*`。

## 4. 数据流

```text
NEI 搜索框
  ↓
NechSearchParserProvider / NechTooltipSearchParserProvider
  ↓
Match.contains(text, query)
  ├─ textMiddleware（Lua 文本变换）
  ├─ containsNormal
  │    ├─ inputMiddleware（Lua / 电压拆分）
  │    └─ CoreMatchEngine.normalContains
  │         └─ PinIn（全拼/双拼/模糊音）
  └─ CoreMatchEngine.shapeMatch（普通匹配失败后）
       └─ ShapeMatcher（双拼 + 形码 + 单键通配）
  ↓
返回 true/false 给 NEI ItemFilter
```

高亮由 `Match.highlightStart` / `highlightRange` 处理；形码查询目前不做精确高亮。

## 5. 职责边界

| 层 | 负责 | 不负责 |
|---|---|---|
| `core` | PinIn、键盘、模糊音、形码、通用接口 | NEI、Minecraft、配置 UI |
| `platform/nei` | NEI 搜索 Provider | 核心匹配算法 |
| `utils.Match` | Lua 中间件、缓存、高亮、NEI 适配 | PinIn/形码实现 |
| `NechConfig` | cfg 读写、模式/开关 | 搜索实现 |
| Lua | 文本/查询的字符串变换 | 物品注册表、NBT、配方 |

## 6. 已知限制

- 形码匹配按单字处理，不支持小鹤音形的词级缩写（例如 `dxug` 代表“大学生”）；
- 小鹤双拼/形码模式强制关闭模糊音；
- 省略 `;` 时会尝试多种分段，结果可能变多；
- NEI 专用 ASM 转换器仍在 `core.transform`，移植到其他平台时需要替换。
