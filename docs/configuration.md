# 配置与命令

配置统一在：

```text
config/NeverEnoughCharacters.cfg
```

本项目**不再使用 NEI 设置界面**，也没有每个 Lua 脚本的单独开关。

## 1. 三种键盘模式

```text
[general]
S:KeyboardType=quanpin
```

| 值 | 含义 |
|---|---|
| `quanpin` | 全拼 |
| `xiaohe` | 小鹤双拼 |
| `xiaohe_shape` | 小鹤双拼 + 形码辅助 |

不再需要 `EnableShapeMarker`。  
`xiaohe_shape` 会启用 `;` 形码、反引号单键通配和自动猜测。

## 2. 模糊音

```text
[fuzzy]
B:EnableFuzzy=true
```

- `EnableFuzzy` 是总开关，**只对全拼生效**；
- 全拼下总开关打开时，再按单项生效：

```text
[ fuzzy ]
EnableFZh2Z
EnableFSh2S
EnableFCh2C
EnableFAng2An
EnableFIng2In
EnableFEng2En
EnableFU2V
```

- `xiaohe` / `xiaohe_shape` 无论总开关如何都强制关闭模糊音。

## 3. Lua 规则

```text
[lua]
B:EnableLuaRules=true
```

- 开启时加载内置 `common.lua`、`gtnh.lua` 以及 `pinin/` 下所有用户脚本；
- 关闭时逗号、括号、GT 电压和用户 Lua 全部不生效；
- 没有单脚本开关。

脚本位置：

```text
pinin/common.lua
pinin/gtnh.lua
pinin/*.lua
```

详细 Lua API 见 [lua.md](lua.md)。

## 4. 命令

### 4.1 `/necf`（推荐）

```text
/necf reload
```

重新读取 cfg、重建 Lua 中间件、刷新 PinIn/形码配置。

```text
/necf mode quanpin
/necf mode xiaohe
/necf mode xiaohe_shape
```

切换模式，并写回 `KeyboardType`。

```text
/necf fuzzy true|false
/necf lua true|false
```

布尔值支持：

```text
true / false / on / off / 1 / 0 / 开 / 关
```

这些命令都会**保存到 cfg**，不只是改内存。

### 4.2 `/nech`（旧命令/调试）

仍保留：

```text
/nech reload
/nech keyboard <方案>
/nech verbose true|false
/nech profile
```

注意：`/nech keyboard` 只改运行时，不写 cfg。  
要持久化请用 `/necf mode`。

## 5. 修改后如何生效

方式一：

```text
/necf reload
```

方式二：重启游戏。

## 6. 推荐流程

1. 用 `/necf mode xiaohe_shape` 切到小鹤 + 形码；
2. 用 `/necf fuzzy true` 或 `false` 控制全拼模糊音；
3. 用 `/necf lua true` 或 `false` 统一开关 Lua 规则；
4. 改了 Lua 文件后执行 `/necf reload`。

## 7. 配置写入实现

`NechConfig` 使用 Forge `Configuration` 读写 cfg：

```java
NechConfig.setMode("xiaohe_shape");
NechConfig.setFuzzy(false);
NechConfig.setLuaRules(true);
NechConfig.reload();
```

`setMode` 等方法会写入文件再重新加载，避免内存与 cfg 不一致。
