# 拼音搜索-Rework-flypy

> **本项目使用 AI 辅助编写。**

这是 NeverEnoughCharacters-Rework 的小鹤双拼/音形分支，面向 GTNH 1.7.10 的 NEI。支持全拼、小鹤双拼、小鹤双拼 + 形码辅助，以及反引号单键通配；配置写在 `config/NeverEnoughCharacters.cfg`，过滤规则可用 Lua 扩展。

## 文档

详细结构、API、Lua、NEI 适配和构建发布说明见 [docs/README.md](docs/README.md)。

- [架构与目录](docs/architecture.md)
- [核心 API](docs/core-api.md)
- [配置与命令](docs/configuration.md)
- [Lua 规则](docs/lua.md)
- [NEI 适配](docs/nei.md)
- [构建与发布](docs/build-release.md)
- [移植指南](docs/porting.md)
- [形码表](docs/dictionary.md)

## 配置（cfg）

键盘模式和模糊音不再通过 NEI 界面维护，统一改：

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

### 模糊音

```text
[fuzzy]
B:EnableFuzzy=true
```

- `EnableFuzzy` 是总开关，仅在全拼模式生效。
- 全拼模式下，总开关打开时，再按 `EnableFZh2Z`、`EnableFIng2In` 等各项设置生效。
- 小鹤双拼 / 小鹤双拼 + 形码：强制关闭模糊音。

### Lua 规则

```text
[lua]
B:EnableLuaRules=true
```

内置过滤规则也走 Lua：

- [common.lua](https://github.com/kanami2024520-jpg/NeverEnoughCharacters-Rework-flypy/blob/main/src/main/resources/assets/nech/lua/common.lua)：忽略逗号和括号；
- [gtnh.lua](https://github.com/kanami2024520-jpg/NeverEnoughCharacters-Rework-flypy/blob/main/src/main/resources/assets/nech/lua/gtnh.lua)：分割 GT 电压，例如 `mvnyc` -> `mv` + `nyc`。

首次启动会释放到 `pinin/`，用户自己的 `.lua` 也会加载。  
没有单独脚本开关，只有 `EnableLuaRules` 总开关；NEI 设置界面不再提供 NECH 选项。

改完 cfg 后可以在游戏里执行：

```text
/nech reload
```

热重载配置和 Lua 脚本，不需要重启游戏。

也可以在游戏里改开关：

```text
/nech mode quanpin
/nech mode xiaohe
/nech mode xiaohe_shape
/nech fuzzy true|false
/nech lua true|false
```

这些命令会同步写回 `NeverEnoughCharacters.cfg`。

## 小鹤音形：双拼 + 形码标记

推荐把 `;` 放在字的结尾：

```text
jbr; / jbra;   金
grf;           罐（grff 不匹配）
dsa; / dsad;   东
xlmx;          想
```

例如：

```text
hljbra; ingot
```

表示：

```text
hljbra; -> 黄金（黄 hl + 金 jb + 形码 ra，; 结尾）
ingot   -> 普通英文搜索词，保持原样
```

`hljbr;` 也可以，金同时保留了 3 键简码和 4 键全码。

也可以连续写：

```text
xlmx;iidsa;xi
```

拆开是：

```text
xlmx;   -> 想
ii      -> 吃
dsa;   -> 东
xi      -> 西
```

即“想吃东西”。

### 省略 `;` 自动猜

匹配顺序：

1. 先按普通双拼/全拼匹配；
2. 普通匹配没有结果时，再尝试形码猜测；
3. token 里带 `;` 或反引号时，优先按形码规则解析。

进入形码解析后，后面的字可以省略 `;`，程序会尝试 0~2 位形码的所有可能：

```text
jbrxlmx;    -> 金 + 想（jbr 省略了 ;）
jbr;xlmxii  -> 金 + 想 + 吃（xlmx 省略了 ;）
jbr         -> 普通双拼没结果时，会尝试金（jb + 形码 r）等形码解释
```

加 `;` 是为了明确结束这个字、缩小范围；不加就让程序猜。

也允许前后带普通字面量，例如：

```text
4xjbr;xmlj
```

表示 `4x` + 金（jbr;）+ 线缆（xm lj）。

反引号 `` ` `` 表示“这一键未知”，不是整字通配。双拼固定 2 键，形码 1~2 键：

```text
j`r;       -> 声母 j，韵母未知，形码 r
``r;       -> 双拼两键都未知，形码 r
jb`;       -> 双拼 jb，形码第一键未知
jbr;       -> 双拼 jb，形码 r
```

注意：

- 带 `;` / 反引号时优先按形码解析；不带时先走普通双拼，普通双拼失败后再尝试形码猜测；
- 省略 `;` 时会尝试所有可能，结果会变多，也可能出现误匹配；
- 不支持小鹤音形的词级缩写（例如 `dxug` 代表“大学生”）；
- `MV`、`HV`、`LV`、`ULV` 等英文/数字 token 会按原样参与匹配。

形码表由 `scripts/generate_shape_dict.py` 从 [rime-flypy](https://github.com/cubercsl/rime-flypy) 生成。

## 构建与发布

构建产物：

```text
NEI-1.7.10-GTNH-flypy-1.0.0.jar
```

仓库内下载：

```text
1.0/NEI-1.7.10-GTNH-flypy-1.0.0.jar
```

发布流程：

- 构建产物提交在 `main` 的版本目录；
- push 到 `main`：发布/更新 `pre-latest` 预发布版本（prerelease）；
- push `v*` tag：发布正式版本，并设为 latest。


