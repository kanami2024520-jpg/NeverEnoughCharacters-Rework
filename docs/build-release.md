# 构建与发布

## 1. 构建环境

- Minecraft 1.7.10 + GTNH Forge 工程；
- Gradle Wrapper；
- 本地/CI 使用 Java 21 可以构建（GTNH 构建插件会处理目标字节码）；
- 需要能访问 GTNH/Maven 依赖。

构建：

```bash
./gradlew build
```

产物目录：

```text
build/libs/
```

## 2. 产物命名

`build.gradle.kts` 中固定：

```kotlin
version = "1.1.0"

base {
    archivesName.set("NEI-1.7.10-GTNH-flypy")
}
```

主 jar：

```text
NEI-1.7.10-GTNH-flypy-1.1.0.jar
```

其他构建产物：

```text
NEI-1.7.10-GTNH-flypy-1.1.0-dev.jar
NEI-1.7.10-GTNH-flypy-1.1.0-dev-preshadow.jar
NEI-1.7.10-GTNH-flypy-1.1.0-sources.jar
```

默认发布只使用主 jar；其他 jar 只保留在 GitHub Actions artifact 里给开发者。

## 3. 发行方式

```text
main
└── 源码、Gradle 构建、GitHub Actions
```

构建产物不提交到 Git 仓库：

- 正式版：GitHub Releases；
- 日常构建：GitHub Actions artifact；
- 不再维护单独的 `NEI` 分支，也不在 `main` 放二进制 jar。

## 4. GitHub Actions

### 4.1 Build

工作流：

```text
Build NEI-1.7.10-GTNH-flypy
```

触发：

- push 到 `main`；
- PR；
- 手动 `workflow_dispatch`。

使用 GTNH 复用构建流程，执行编译、检查、服务器启动测试，并上传构建 artifacts。

### 4.2 Release

工作流：

```text
Release NEI-1.7.10-GTNH-flypy
```

触发：

- push 到 `main`；
- push `v*` tag；
- 手动 `workflow_dispatch`。

行为：

| 触发 | 发布 |
|---|---|
| `main` push | 更新 `pre-latest` 预发布（prerelease=true） |
| `v*` tag | 发布对应 tag 的正式版本（prerelease=false） |

正式发布只上传：

```text
NEI-1.7.10-GTNH-flypy-1.1.0.jar
```

不会把 dev/sources/preshadow 放进 Release asset。

## 5. 发布正式版

确认代码和 Action 构建通过后：

```bash
git tag v1.1.0
git push origin v1.1.0
```

然后 Release 工作流会用 `v1.1.0` 创建正式 Release，并设为 latest。

如果只是日常构建，不需要打 tag；`main` push 会自动更新 `pre-latest`。

## 6. 发布新版本

1. 修改 `build.gradle.kts` 的版本号；
2. 提交并推送 `main`；
3. 等待 Build/Release 工作流通过；
4. 打 `v<version>` tag 并推送；
5. Release 工作流会构建并发布正式版。

构建产物只出现在 GitHub Releases 和 Actions artifact，不提交到仓库。

## 7. 版本号

当前版本：

```text
1.1.0
```

版本号在 `build.gradle.kts` 的 `version` 中维护。
