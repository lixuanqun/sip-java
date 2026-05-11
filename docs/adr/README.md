# Architecture Decision Records (ADR)

本目录记录本项目所有**重要且不易回退**的架构决策。
每条 ADR 是不可变的：决策一旦写下，**不修改、不删除**。
后续如果要推翻或修订，新增一条 ADR，并把旧的状态改为 `Superseded`。

## 为什么要写 ADR

- 让新成员快速理解"为什么是现在这个样子"
- 避免重复争论同一个已经讨论过的问题
- 给未来的"回头看"提供完整上下文（决策时知道什么、不知道什么、当时的权衡）

## 格式

每篇 ADR 包含：
- **Status**：`Proposed` / `Accepted` / `Deprecated` / `Superseded by ADR-NNNN`
- **Context**：为什么要做这个决策，背景是什么
- **Options Considered**：候选方案，各自的优缺点
- **Decision**：选了什么，为什么
- **Consequences**：决策带来的好与坏
- **When to Reconsider**：什么情况下需要重新评估
- **References**：参考资料

## 索引

| 编号 | 标题 | 状态 |
| ---- | ---- | ---- |
| [ADR-0001](0001-transport-layer-selection.md) | 传输层选型：JDK 21 虚拟线程 + NIO vs Netty | Accepted |
| [ADR-0002](0002-transaction-layer-design.md) | 事务层设计：四 FSM + 时间轮 + 虚拟线程 | Accepted |
