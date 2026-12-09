# 形码表

## 1. 文件位置

```text
src/main/resources/assets/nech/shape_dict.txt
```

运行时资源路径：

```text
/assets/nech/shape_dict.txt
```

## 2. 生成脚本

```text
scripts/generate_shape_dict.py
```

用法：

```bash
python3 scripts/generate_shape_dict.py /path/to/rime-flypy \
  > src/main/resources/assets/nech/shape_dict.txt
```

输入来自 [rime-flypy](https://github.com/cubercsl/rime-flypy)：

```text
flypydz.dict.yaml
flypy/flypy.primary.dict.yaml
```

脚本只读取单字条目，生成：

```text
字<TAB>双拼码1,双拼码2<TAB>形码1,形码2
```

示例：

```text
想	xl	m,mx
东	ds	a,ad
金	jb	r,ra
合	ge,he	r,rk
```

## 3. 字段说明

| 字段 | 说明 |
|---|---|
| 第 1 列 | 单个汉字 |
| 第 2 列 | 该字可能的双拼码，逗号分隔 |
| 第 3 列 | 该字可能的 1 位/2 位形码，逗号分隔 |

- 多音字会有多个双拼码；
- 1 位形码和 2 位形码都会写入；
- 空形码表示没有形码数据。

## 4. 规模

当前数据：

```text
汉字：8,445
双拼码：415
形码：696
双拼映射条目：9,001
形码映射条目：17,012
文本大小：约 103 KB
```

放进 jar 后由 zip 压缩，实际约 49 KB。  
当前不额外做 GZIP/二进制压缩；加载 100 KB 文本的开销可以忽略。

## 5. 运行时索引

`ShapeMatcher` 启动时构建：

```text
双拼码 -> 汉字集合
汉字 -> 形码集合
形码 -> 汉字集合
```

支持：

- 精确双拼/形码；
- 反引号单键通配，例如 `j?`、`?a`、`??`；
- 多音字和多个形码。

## 6. 查询中的形码

```text
jbra;     金
xlmx;     想
dsad;     东
```

- 双拼固定 2 键；
- 形码 1~2 键；
- `;` 在字尾，表示结束/缩小范围；
- 省略 `;` 时会尝试 0~2 位形码；
- 反引号表示单个未知键，不是整个字通配。

## 7. 不支持的内容

- 不包含小鹤音形的词级缩写规则；
- 不包含多字词整体编码；
- 匹配是逐字进行的；
- 词级缩写（例如 `dxug` 代表“大学生”）需要额外规则，当前不支持。

## 8. 更新数据

上游 rime-flypy 更新后：

1. 拉取新源码；
2. 重新执行生成脚本；
3. 构建并测试；
4. 更新版本和发布。

形码表变化可能影响匹配结果，建议保留旧版 jar 以便回退。
