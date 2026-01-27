# Maven 包发布指南

本文档介绍如何将 SIP Netty Spring Boot 库发布到 GitHub Packages Maven 仓库。

## 目录

- [发布方式](#发布方式)
- [自动发布 (推荐)](#自动发布-推荐)
- [手动发布](#手动发布)
- [使用已发布的包](#使用已发布的包)
- [版本管理](#版本管理)
- [常见问题](#常见问题)

## 发布方式

### 自动发布 (推荐)

#### 方式一：创建 Release

1. 在 GitHub 仓库页面，点击 **Releases** → **Create a new release**
2. 创建一个新的 tag（如 `v1.0.0`）
3. 填写 Release 标题和描述
4. 点击 **Publish release**
5. GitHub Actions 将自动构建并发布包到 GitHub Packages

#### 方式二：手动触发 Workflow

1. 进入仓库的 **Actions** 页面
2. 选择 **Maven Publish** workflow
3. 点击 **Run workflow**
4. 可选：输入自定义版本号
5. 点击 **Run workflow** 按钮

### 手动发布

如果需要从本地发布，按以下步骤操作：

#### 1. 配置 Maven settings.xml

在 `~/.m2/settings.xml` 中添加 GitHub 认证信息：

```xml
<settings xmlns="http://maven.apache.org/SETTINGS/1.0.0"
          xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
          xsi:schemaLocation="http://maven.apache.org/SETTINGS/1.0.0
                              https://maven.apache.org/xsd/settings-1.0.0.xsd">

  <servers>
    <server>
      <id>github</id>
      <username>你的GitHub用户名</username>
      <password>你的GitHub Personal Access Token</password>
    </server>
  </servers>

</settings>
```

#### 2. 创建 Personal Access Token

1. 进入 GitHub → Settings → Developer settings → Personal access tokens → Tokens (classic)
2. 点击 **Generate new token (classic)**
3. 勾选以下权限：
   - `write:packages` - 发布包
   - `read:packages` - 下载包
   - `delete:packages` - 删除包（可选）
4. 生成并保存 token

#### 3. 执行发布命令

```bash
# 构建并发布
mvn clean deploy

# 或者跳过测试发布
mvn clean deploy -DskipTests
```

## 使用已发布的包

### 1. 配置 Maven settings.xml

在 `~/.m2/settings.xml` 中添加：

```xml
<settings>
  <servers>
    <server>
      <id>github</id>
      <username>你的GitHub用户名</username>
      <password>你的GitHub Personal Access Token</password>
    </server>
  </servers>
</settings>
```

> **注意**: 即使是公开仓库，GitHub Packages 也需要认证才能下载。

### 2. 在项目 pom.xml 中添加仓库

```xml
<repositories>
    <repository>
        <id>github</id>
        <url>https://maven.pkg.github.com/lixuanqun/sip-java</url>
        <snapshots>
            <enabled>true</enabled>
        </snapshots>
    </repository>
</repositories>
```

### 3. 添加依赖

```xml
<dependency>
    <groupId>com.sip</groupId>
    <artifactId>sip-netty-spring-boot</artifactId>
    <version>1.0.0</version>
</dependency>
```

### 4. Gradle 配置

```groovy
// build.gradle
repositories {
    maven {
        url = uri("https://maven.pkg.github.com/lixuanqun/sip-java")
        credentials {
            username = project.findProperty("gpr.user") ?: System.getenv("GITHUB_USERNAME")
            password = project.findProperty("gpr.key") ?: System.getenv("GITHUB_TOKEN")
        }
    }
}

dependencies {
    implementation 'com.sip:sip-netty-spring-boot:1.0.0'
}
```

## 版本管理

### 版本号规范

遵循 [语义化版本](https://semver.org/lang/zh-CN/) 规范：

- **MAJOR.MINOR.PATCH** (如 `1.0.0`)
- **MAJOR**: 不兼容的 API 修改
- **MINOR**: 向下兼容的功能新增
- **PATCH**: 向下兼容的问题修正

### 更新版本号

```bash
# 设置新版本
mvn versions:set -DnewVersion=1.1.0

# 或者使用插件自动递增
mvn versions:set -DnextSnapshot=true  # 快照版本
```

### 快照版本 vs 正式版本

- **快照版本** (`1.0.0-SNAPSHOT`): 开发中的版本，可以被覆盖
- **正式版本** (`1.0.0`): 发布的稳定版本，不可覆盖

## GitHub Actions 配置说明

### CI Workflow (`ci.yml`)

- **触发条件**: push 到 main/master/develop 分支，或 PR
- **功能**: 编译、测试、打包
- **Java 版本**: 测试 JDK 17 和 21

### Publish Workflow (`maven-publish.yml`)

- **触发条件**: 创建 Release 或手动触发
- **功能**: 构建并发布到 GitHub Packages
- **权限**: 需要 `packages: write`

### Secrets 配置

GitHub Actions 使用内置的 `GITHUB_TOKEN`，无需额外配置 secrets。

如果需要发布到其他仓库，可以添加自定义 token：

1. 进入仓库 Settings → Secrets and variables → Actions
2. 添加 `MAVEN_GPG_PRIVATE_KEY` 和 `MAVEN_GPG_PASSPHRASE`（如需签名）

## 常见问题

### Q: 发布失败，提示权限不足？

A: 检查以下项目：
1. Personal Access Token 是否有 `write:packages` 权限
2. Token 是否过期
3. settings.xml 中的 server id 是否与 pom.xml 中的 repository id 匹配

### Q: 下载包时提示 401 Unauthorized？

A: GitHub Packages 需要认证，即使是公开仓库。请配置 settings.xml 中的认证信息。

### Q: 如何删除已发布的版本？

A: 
1. 进入仓库的 **Packages** 页面
2. 选择要删除的包版本
3. 点击 **Delete this version**

> 注意：正式版本删除后，相同版本号不能重新发布。

### Q: 如何查看已发布的包？

A: 
1. 进入 GitHub 仓库页面
2. 右侧边栏点击 **Packages**
3. 或访问 `https://github.com/用户名/仓库名/packages`

## 发布检查清单

发布前请确认：

- [ ] 所有测试通过 (`mvn test`)
- [ ] 版本号已更新 (`pom.xml`)
- [ ] CHANGELOG 已更新
- [ ] 文档已更新
- [ ] 代码已合并到主分支
- [ ] 创建了对应的 Git tag

## 相关链接

- [GitHub Packages 文档](https://docs.github.com/en/packages)
- [Maven Deploy Plugin](https://maven.apache.org/plugins/maven-deploy-plugin/)
- [语义化版本规范](https://semver.org/lang/zh-CN/)
