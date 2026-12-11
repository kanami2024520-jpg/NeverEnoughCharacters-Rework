# 拼音搜索-Rework-flypy

> **本项目使用 AI 辅助编写。**

这是 `NeverEnoughCharacters-Rework` 的 **小鹤双拼 + 小鹤音形混合输入** 分支，面向 **GTNH 1.7.10 + NEI 2.0**。

全拼和小鹤双拼是上游原本就有的能力，本项目保留支持；这个分支的重点是**把双拼和形码放进同一个查询里**：

- 知道读音：只写双拼，例如 `ff` 粉、`ic` 超；
- 知道写法：在双拼后补 1~2 位形码，例如 `ybjd` 铟、`ict` 超；
- 同一个词里可以 2 码、3 码、4 码混着写，例如 `ybjdff` 铟粉、`icuiksict` 超时空超；
- 英文、数字原样写，例如 `4xjbraxmlj` 4x金线缆；
- `;` 不是必须的，大多数场景不加也能得到理想结果，只在需要明确结束或缩小范围时使用。

形码表覆盖 8000+ 汉字，常用字基本都在表内。

当前版本：**1.1.0**

## 混合输入示例

```text
ybjdff        铟fen          铟粉
4xjbraxmlj    4x金xianlan    4x金线缆
icuiksict     chaoshikong超   超时空超
gajv          钆
``jvdk        ``jv ding      钆锭/钇锭
```

| 输入 | 结果 | 拆法 |
|---|---|---|
| `ybjdff` | 铟粉 | `yb` 铟 + `jd` 形码；`ff` 粉 |
| `4xjbraxmlj` | 4x金线缆 | `4x` 原样；`jbra` 金；`xm` 线；`lj` 缆 |
| `icuiksict` | 超时空超 | `ic` 超；`ui` 时；`ks` 空；`ict` 超（`ic` + `t`） |
| `gajv` | 钆 | `ga` 钆；`jv` 形码 |

反引号示例：

```text
``jvdk   -> 钆锭 / 钇锭
```

- 一个反引号表示这一键未知；
- 两个反引号表示双拼两键都未知；
- `jv` 是钆/钇共用的形码，`dk` 是锭的双拼。

这些例子体现的是同一件事：**知道读音、知道写法，就可以 3 码/4 码混着输入。**

## 下载

- [GitHub Release v1.1.0](https://github.com/kanami2024520-jpg/NeverEnoughCharacters-Rework-flypy/releases/tag/v1.1.0)
- [GitHub Actions 构建产物](https://github.com/kanami2024520-jpg/NeverEnoughCharacters-Rework-flypy/actions)

```text
NEI-1.7.10-GTNH-flypy-1.1.0.jar
```

## 安装

1. 使用 GTNH 1.7.10 整合包；
2. 将 jar 放入 `minecraft/mods/`；
3. **不要同时安装其他 NECH 分支**，它们不兼容；
4. 启动游戏，首次运行会生成：
   - `config/NeverEnoughCharacters.cfg`
   - `pinin/common.lua`
   - `pinin/gtnh.lua`
5. 进入游戏后切到混合模式：

   ```text
   /nech mode xiaohe_shape
   ```

   然后就可以按下面的混合模式搜索。

## 功能

### 混合模式

在 `xiaohe_shape` 模式下，每个字先写 2 键双拼，后面可以再补 1~2 键形码：

```text
jbr; / jbra;   金
grf;           罐（grff 不匹配）
dsa; / dsad;   东
xlmx;          想
```

也可以和英文、数字、其他字混在同一个查询里：

```text
hljbra; ingot   -> 黄金 + ingot
4xjbraxmlj      -> 4x金线缆
ybjdff          -> 铟粉
```

不知道某个字怎么拆时，用 `/nech code 金锭` 查它的双拼、形码和组合码。

### `;` 是可选的

大多数查询不需要 `;`：

```text
ybjdff
4xjbraxmlj
icuiksict
gajv
``jvdk
```

匹配顺序：

1. 先按普通双拼/全拼匹配；
2. 普通匹配没有结果时，再尝试形码猜测；
3. token 里带 `;` 或反引号时，优先按形码规则解析。

所以不加 `;` 也不会一上来就乱猜。`;` 只作为保守补充：候选太多、同音字干扰，或者你想把某一段形码明确锁死时再加。

### 反引号单键通配

反引号表示“这一键未知”，不是整字通配。双拼固定 2 键，形码 1~2 键：

```text
j`r;       -> 声母 j，韵母未知，形码 r
``r;       -> 双拼两键都未知，形码 r
jb`;       -> 双拼 jb，形码第一键未知
jbr;       -> 双拼 jb，形码 r
```

### 简码 / 全码规则

形码表按 `primary` 的实际编码决定：

- `金`：`jbr` 和 `jbra` 都匹配；
- `东`：`dsa` 和 `dsad` 都匹配；
- `罐`：只有 `grf` 匹配，`grff` 不匹配；
- `想`：使用 `xlmx`。

所以 `金` 既可以用 3 键 `jbr`，也可以用 4 键 `jbra`，按需要选。

### 普通拼音（上游保留）

全拼和小鹤双拼是上游原本就有的能力，不是本分支新增的重点：

- 全拼：`wdke` 在双拼模式下不生效，全拼模式按全拼匹配；
- 小鹤双拼：`wdke` 匹配“外壳”；
- 普通双拼优先匹配，避免形码猜测干扰正常查询。

### Lua 规则

内置过滤规则也走 Lua：

- [common.lua](https://github.com/kanami2024520-jpg/NeverEnoughCharacters-Rework-flypy/blob/main/src/main/resources/assets/nech/lua/common.lua)：忽略逗号和括号；
- [gtnh.lua](https://github.com/kanami2024520-jpg/NeverEnoughCharacters-Rework-flypy/blob/main/src/main/resources/assets/nech/lua/gtnh.lua)：分割 GT 电压，例如 `mvnyc` -> `mv` + `nyc`。

首次启动会释放到 `pinin/`，用户自己的 `.lua` 也会加载。  
没有单独脚本开关，只有 `EnableLuaRules` 总开关。

## 配置

统一改：

```text
config/NeverEnoughCharacters.cfg
```

### 三种模式

```text
[general]
S:KeyboardType=quanpin
```

```text
全拼                 KeyboardType=quanpin
小鹤双拼             KeyboardType=xiaohe
小鹤双拼 + 形码辅助  KeyboardType=xiaohe_shape
```

混合模式对应 `xiaohe_shape`。

### 模糊音

```text
[fuzzy]
B:EnableFuzzy=true
```

- `EnableFuzzy` 仅对全拼生效；
- 小鹤双拼 / 小鹤双拼 + 形码强制关闭模糊音。

### Lua

```text
[lua]
B:EnableLuaRules=true
```

关闭后逗号、括号、GT 电压和用户 Lua 全部不生效。

## 命令

所有配置命令统一在 `/nech`：

```text
/nech reload
/nech mode quanpin
/nech mode xiaohe
/nech mode xiaohe_shape
/nech fuzzy true|false
/nech lua true|false
```

调试命令：

```text
/nech verbose true|false
/nech profile
```

查询编码：

```text
/nech code 金锭
```

输出每个字的双拼、形码候选和可直接粘贴的组合码，支持一次查询多个词：

```text
[金锭]  2 字
  金: jb + r/ra → jbr | jbra
  锭: dk + jr → dkjr
  双拼: jbdk
  最短: jbrdkjr
  最长: jbradkjr
```

- `最短`：逐字取双拼 + 最短形码；
- `最长`：逐字取双拼 + 最长形码；
- 两个汇总都取多音字的首读音；
- 形码表覆盖 8000+ 汉字，常用字基本都在表内。

`mode/fuzzy/lua` 会写回 cfg；`reload` 会重新读取 cfg、重建 Lua 中间件、刷新匹配器。

## 注意

- `;` 是保守补充：普通匹配优先，失败后才走形码猜测，结果可能变多，也可能误匹配；
- 不支持小鹤音形的词级缩写（例如 `dxug` 代表“大学生”）；
- `MV`、`HV`、`LV`、`ULV` 等英文/数字 token 会按原样参与匹配；
- NEI 设置界面不再提供 NECH 选项；
- 形码表由 `scripts/generate_shape_dict.py` 从 [rime-flypy](https://github.com/cubercsl/rime-flypy) 生成。

## 构建与发布

构建产物：

```text
NEI-1.7.10-GTNH-flypy-1.1.0.jar
```

当前正式发布：

```text
v1.1.0  Latest
```

历史版本见 [Releases](https://github.com/kanami2024520-jpg/NeverEnoughCharacters-Rework-flypy/releases)。

构建产物不提交到 Git 仓库：

- 正式版：GitHub Releases；
- 日常构建：GitHub Actions artifact；
- `main` 只保留源码、构建流程和文档。

发布流程：

- push 到 `main`：更新 `pre-latest` 预发布；
- push `v*` tag：发布正式版本，并设为 latest。

## 文档

详细结构、API、Lua、NEI 适配和移植说明见 [docs/README.md](docs/README.md)。

- [架构与目录](docs/architecture.md)
- [核心 API](docs/core-api.md)
- [配置与命令](docs/configuration.md)
- [Lua 规则](docs/lua.md)
- [NEI 适配](docs/nei.md)
- [构建与发布](docs/build-release.md)
- [移植指南](docs/porting.md)
- [形码表](docs/dictionary.md)

## 许可证

GPL-3.0，沿用上游 NeverEnoughCharacters-Rework。
