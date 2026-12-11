# 文档索引

这是 `NeverEnoughCharacters-Rework-flypy` 的技术文档。

| 文档 | 内容 |
|---|---|
| [architecture.md](architecture.md) | 仓库结构、源码分层、数据流、模块职责 |
| [core-api.md](core-api.md) | `SearchEngine`、`ShapeMatcher` 等核心 API 与匹配规则 |
| [configuration.md](configuration.md) | cfg 配置项、三种键盘模式、`/nech` 命令、热重载 |
| [lua.md](lua.md) | Lua 规则 API、内置脚本、用户脚本、AND 语义 |
| [nei.md](nei.md) | NEI 适配层、搜索 Provider、tooltip、ASM 兼容 |
| [build-release.md](build-release.md) | 构建产物、`main`、Action、预发布与正式发布 |
| [porting.md](porting.md) | 向 JEI / EMI / 原版创造搜索移植时的接口与边界 |
| [dictionary.md](dictionary.md) | 形码表格式、生成脚本、匹配数据说明 |

## 项目定位

本项目是 `NeverEnoughCharacters-Rework` 的小鹤双拼/音形分支，面向 GTNH 1.7.10 的 NEI。

特色是 **小鹤双拼 + 小鹤音形混合输入**：知道读音写双拼，知道写法补形码，同一个查询里可以 2/3/4 码混写。全拼和小鹤双拼是上游保留能力，不是本分支新增的重点。

主要能力：

- 小鹤双拼 + 形码混合输入，`;` 可选；
- 形码表覆盖 8000+ 汉字；
- 反引号表示单个未知键；
- Lua 过滤规则（逗号、括号、GT 电压、用户自定义）；
- `/nech code` 查询字的双拼、形码和组合码；
- 无 NEI 设置界面，统一 cfg 配置；
- `/nech` 命令修改配置并热重载。

## 常用命令

```text
/nech reload
/nech mode quanpin|xiaohe|xiaohe_shape
/nech fuzzy true|false
/nech lua true|false
/nech code 金锭
```

`/nech code` 查询单个或多字的双拼、形码候选和组合码。

## 仓库

<https://github.com/kanami2024520-jpg/NeverEnoughCharacters-Rework-flypy>
