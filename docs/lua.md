# Lua 规则

Lua 规则用于在匹配前处理**物品文本**和**搜索查询**。

## 1. 加载方式

- 总开关：`[lua] EnableLuaRules=true`；
- 内置脚本：

```text
assets/nech/lua/common.lua
assets/nech/lua/gtnh.lua
```

- 首次启动会把内置脚本释放到游戏目录：

```text
pinin/common.lua
pinin/gtnh.lua
```

- 同时加载 `pinin/` 下所有用户 `.lua`；
- 没有单脚本开关，`EnableLuaRules=false` 时全部不加载；
- 修改脚本后执行 `/nech reload` 或在游戏里重新加载。

## 2. API

每个脚本可以定义三个全局函数：

```lua
function name()
  return "脚本名"
end

function text_handler(s)
  -- 处理物品名/tooltip，必须返回字符串
  return s
end

function input_handler(s)
  -- 处理搜索词，返回字符串表或 nil
  return nil
end
```

### `name()`

脚本名称，仅用于标识/日志。不再用于 NEI 单独开关。

### `text_handler(s)`

- `s`：物品名或 tooltip 文本；
- 返回值：处理后的字符串；
- 如果函数返回 `nil` 会出错，必须返回字符串；
- 多个脚本按加载顺序依次处理。

### `input_handler(s)`

- `s`：玩家输入的搜索词；
- 返回一个字符串表，例如：

```lua
return { "mv", "nyc" }
```

- 返回 `nil` 或空表：不添加额外条件；
- 多个脚本返回的字符串会合并；
- 当前 `Match` 对这些字符串采用 **AND** 语义：所有字符串都匹配，结果才算匹配。

> 不是 OR。需要“多个候选之一”时，不能直接靠返回多个字符串实现。

## 3. 内置脚本

### `common.lua`

```lua
function name()
  return "common"
end

function text_handler(s)
  s = string.gsub(s, ",", "")
  s = string.gsub(s, "[()]", "")
  return s
end

function input_handler(s)
  return nil
end
```

作用：

- 匹配时忽略逗号；
- 匹配时忽略括号。

### `gtnh.lua`

```lua
local voltages = {
  "ulv", "lv", "mv", "hv", "ev", "iv", "luv", "zpm",
  "uv", "uhv", "uev", "uiv", "umv", "uxv", "max"
}

function name()
  return "gtnh"
end

function input_handler(s)
  for _, v in ipairs(voltages) do
    if string.sub(s, 1, #v) == v and #s > #v then
      local rest = string.sub(s, #v + 1)
      if string.match(rest, "^%w+") then
        return { v, rest }
      end
    end
  end
  return nil
end
```

作用：

```text
mvnyc -> { "mv", "nyc" }
```

这是 GTNH 专用规则，只在当前 GTNH 分支内置。  
主分支/其他平台可以不放这个脚本。

## 4. 自定义示例

### 文本别名

```lua
function name()
  return "alias"
end

function text_handler(s)
  return string.gsub(s, "末影粉末", "末影粉")
end

function input_handler(s)
  return nil
end
```

### 搜索词扩展

```lua
function name()
  return "expand"
end

function text_handler(s)
  return s
end

function input_handler(s)
  if s == "gt" then
    return { "gregtech" }
  end
  return nil
end
```

## 5. 注意事项

- 只能做字符串处理，不能访问物品注册表、NBT、配方；
- 不要写死循环或大量正则，NEI 搜索会频繁调用；
- `input_handler` 不是 OR；
- 脚本报错会被部分捕获，但最好保证返回值类型正确；
- LuaJ 使用标准 Lua 环境，可用 `string`、`table` 等标准库。
