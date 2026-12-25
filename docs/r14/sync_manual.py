"""Append R14 at its original stage; preserve prior archived explanations byte-for-byte."""
from pathlib import Path
import hashlib
import json
import re
import xml.etree.ElementTree as ET
from inspect_lab_heap import inspect

ROOT = Path(__file__).resolve().parents[2]
MANUAL = ROOT.parent / "mall从零编写与部署-实施手册.md"
OUT = ROOT / "mall-admin/target/verification"
STAMP = "2026-12-13"


def sha(data):
    return hashlib.sha256(data).hexdigest()


def source_files():
    ordered = [
        "mall-auth/pom.xml", "mall-gateway/pom.xml", "mall-admin/pom.xml",
        "mall-auth/src/main/java/com/yuan/mallauth/protection/AccountProtectionConfig.java",
        "mall-auth/src/main/java/com/yuan/mallauth/protection/AccountDependencyFacade.java",
        "mall-auth/src/main/java/com/yuan/mallauth/service/AuthSessionService.java",
        "mall-auth/src/main/resources/application.properties",
        "mall-auth/src/main/resources/application-r14.properties",
        "mall-gateway/src/main/java/com/yuan/mallgateway/protection/ClientSourceKeyResolver.java",
        "mall-gateway/src/main/java/com/yuan/mallgateway/protection/VerifiedIdentityKeyResolver.java",
        "mall-gateway/src/main/resources/r14-token-bucket.lua",
        "mall-gateway/src/main/java/com/yuan/mallgateway/protection/RedisTokenBucket.java",
        "mall-gateway/src/main/java/com/yuan/mallgateway/protection/GatewayProtectionConfig.java",
        "mall-gateway/src/main/java/com/yuan/mallgateway/protection/R14RateLimitGatewayFilterFactory.java",
        "mall-gateway/src/main/resources/application.properties",
        "mall-gateway/src/main/resources/application-r14.properties",
        "mall-admin/src/main/java/com/yuan/malladmin/export/ExportObservabilityConfig.java",
        "mall-admin/src/main/resources/application.properties",
        "mall-admin/src/main/resources/application-r14.properties",
        "mall-auth/src/test/java/com/yuan/mallauth/AccountDependencyFacadeTest.java",
        "mall-auth/src/test/java/com/yuan/mallauth/SessionLogicConfigTest.java",
        "mall-gateway/src/test/java/com/yuan/mallgateway/R14ProtectionTest.java",
        "mall-gateway/src/test/java/com/yuan/mallgateway/RedisTokenBucketTest.java",
        "mall-admin/src/test/java/com/yuan/malladmin/export/ExportObservabilityTest.java",
        "docs/http/r14-protection.http",
    ]
    ordered += [p.relative_to(ROOT).as_posix() for p in sorted((ROOT / "docs/r14").rglob("*"))
                if p.is_file() and p.suffix in {".xml", ".java", ".ps1", ".py", ".yml", ".md"}
                and p.name != "R14-验收报告.md"]
    return list(dict.fromkeys(ordered))


NOTES = {
    "AccountProtectionConfig.java": "先定义保护规则。circuitConfig决定何时打开；Customizer把规则交给框架工厂；Bulkhead的4个许可限制并发，零等待避免额外排队。MeterRegistry只观察可用许可，不代替保护本身。",
    "AccountDependencyFacade.java": "AuthSessionService改为调用verify。先获取Bulkhead许可，再进入CircuitBreaker，最后verifyRemote调用Feign并验证结果。401转换为被忽略的业务异常；其他故障转换为503。门面没有签发Token。",
    "AuthSessionService.java": "构造器从AdminAccountClient切换到AccountDependencyFacade。login的第一步改为accountDependency.verify；只有正常返回才继续原StpLogic/Redis会话链。current与logout的旧行为保留。",
    "ClientSourceKeyResolver.java": "LOGIN的主体来自socket地址。未知来源报错，不用客户端X-Forwarded-For或userId。此类只返回主体字符串，不访问Redis、不验证密码。",
    "VerifiedIdentityKeyResolver.java": "ADMIN/MEMBER先向固定auth的/me验证Bearer，检查业务code和loginType后才返回主体。只带必要Authorization；HTTP401保留为401，故障映射503。timeout控制响应式等待，不证明远端物理结束。",
    "r14-token-bucket.lua": "Redis在一个原子脚本内补令牌、扣令牌和设置TTL。TIME是Redis自己的时间；HMGET/HSET存储桶状态。返回1才放行，返回0代表无额度。",
    "RedisTokenBucket.java": "把routeId与可信主体摘要化，交给ReactiveStringRedisTemplate执行Lua。不阻塞网关事件线程，不把Redis异常转换为允许。single要求恰好一个结果，空返回也是错误。",
    "GatewayProtectionConfig.java": "先提供来源解析器、WebClient和Redis桶，再让过滤器注入。WebClient限制连接/读取及响应体大小，拒绝配置中的用户信息、查询串和片段；不会把客户端请求地址当远端地址。",
    "R14RateLimitGatewayFilterFactory.java": "读取路由mode选择KeyResolver，拿到可信主体后调用桶。允许才chain.filter；拒绝429；身份或Redis故障受控返回。OrderedGatewayFilter(-20)保证StripPrefix前执行；关闭时直接保持旧路由行为。",
    "ExportObservabilityConfig.java": "只在导出启用时注册MeterBinder。使用现有ExportMetrics和statisticsExecutor，新增采样而不新增线程池或业务调度。queueSize/active是当前值，executorCompleted不等于业务成功。",
    "AccountDependencyFacadeTest.java": "使用真实CircuitBreaker工厂和内存客户端验证业务401排除、故障开路、半开恢复、信号量拒绝、慢调用统计、调用线程/MDC和失败不登录。不连接admin或Redis。",
    "SessionLogicConfigTest.java": "已有Bean连接测试补上新门面的依赖，仍不发远端请求、不登录。证明构造器切换后admin/member两类StpLogic仍可连接。",
    "R14ProtectionTest.java": "使用内存WebClient响应与Redis桶替身验证可信身份、429/503、错误不转发、路由挂载和关闭行为。不代表真实Lua、多网关或实际网络超时通过。",
    "RedisTokenBucketTest.java": "验证Java与脚本执行器之间的参数和结果契约：1允许、0拒绝、异常/空结果报错。没有启动Redis，不冒充脚本原子性实测。",
    "ExportObservabilityTest.java": "用本地线程池与SimpleMeterRegistry验证已注册的队列和业务采样值，不连接数据库或文件下载。",
    "R14JvmLab.java": "独立JVM学习入口：有界线程池、可释放门闩和16MiB静态保留。RETAIN/RELEASE是实验指令，不是新增业务API。带等待上限和退出保护。",
    "AccountFailureStub.java": "由学习者手动启动的loopback失败桩，只返回401/503，从不返回principal或token。slow等待3500ms用来观察真实读取超时；120秒自动关闭。",
    "Collect-JvmEvidence.ps1": "只启动并诊断自己的R14JvmLab子进程，采集前后线程栈、堆直方图、GC和可选堆文件。finally仅终止该确切子进程，不扫描或杀死现有mall进程。",
    "inspect_lab_heap.py": "仅接受指定小型实验HPROF，解析实际类/实例/数组/根引用，检查16个1MiB payload。不是通用MAT，也不计算精确支配树Retained Heap。",
    "Measure-ReadEndpoint.ps1": "由学习者运行，只允许本机网关商品列表GET。记录HTTP和业务code以及延迟，避免把401算成功。顺序采样不是并发压测，输出不含token或响应体。",
    "prometheus.yml": "宿主机Prometheus抓取三个loopback管理端口的示例。不能把host.docker.internal当作可访问宿主机loopback的保证。",
    "maven-settings.xml": "本机学习构建使用的无凭据Central镜像和缓存位置，不是应用运行配置，也不会把环境变量写入容器。",
    "sync_manual.py": "文档同步工具，不参与应用运行。嵌入完整代码与全流程理解，并核对R10/R11原文摘要及原文档字节保留。",
    "r14-protection.http": "你手动执行的请求示例，变量由私有HTTP环境提供，不在文件内填写真实密码/token。",
    "全流程理解.md": "本阶段完整连续讲解，知识点、步骤、方法和证据在12.9同步呈现。",
    "运行验收记录.md": "真实运行待执行清单，不能用离线测试或独立实验代替填写。",
}


def note(relative):
    name = Path(relative).name
    if name == "pom.xml":
        return "修改模块依赖，版本由现有Spring Boot/Cloud BOM管理。依赖Jar存在不证明保护自动生效，还需门面、过滤器、配置和实际调用。"
    if name == "application.properties":
        return "保留本模块原配置，补入R14传输、管理端口或路由挂载。auth显式关闭内部异步包装；gateway的保护默认关闭。不要把环境占位符改成文档中的真实密码。"
    if name == "application-r14.properties":
        return "追加r14 profile时启用对应观测/保护。它不是独立启动类，也不替换已有discovery profile。gateway不在这里部分重定义routes列表。"
    return NOTES.get(name, "本阶段配套实现与学习材料，具体作用见下方完整内容。")


def main():
    original = MANUAL.read_bytes()
    if b"<!-- BEGIN_R14_IMPLEMENTATION -->" in original:
        raise RuntimeError("R14 already exists; refusing to append a duplicate")
    archive = {}
    for label, begin, end, expected in [
        ("R10", b"<!-- BEGIN_R10_ORIGINAL_RESPONSE msg_06a0cbb92c6bd917016b19ffc1cc0c8191af4844166f9d1ffe -->", b"<!-- END_R10_ORIGINAL_RESPONSE -->", "9fb3cebb8d8145975682415580b46ef071bbfc1006bda56edea26f18c055974a"),
        ("R11", b"<!-- BEGIN_R11_COMPLETE_EXPLANATION -->", b"<!-- END_R11_COMPLETE_EXPLANATION -->", "45a083dec2ad548be97d9de44b0ccb3a57d81818c3b9e0b7ee49d5e4f03ad07b"),
    ]:
        # Some historical END markers include a message suffix. Find the actual marker on its line.
        start = original.index(begin) + len(begin)
        end_start = original.find(end, start)
        if end_start < 0:
            prefix = end.split(b" -->")[0]
            end_start = original.index(prefix, start)
        body = original[start:end_start].strip()
        digest = sha(body)
        if digest != expected:
            raise RuntimeError(f"{label} archived body differs before editing: {digest}")
        archive[label] = digest
    files = source_files()
    evidence = {"date": STAMP, "scope": "implementation + offline tests + isolated bounded JVM lab; live mall acceptance pending",
                "files": {p: sha((ROOT / p).read_bytes()) for p in files}, "tests": [], "preserved": archive}
    for module in ("mall-auth", "mall-gateway", "mall-admin"):
        for path in sorted((ROOT / module / "target/surefire-reports").glob("TEST-*.xml")):
            report = ET.parse(path).getroot()
            if module == "mall-admin" and not report.attrib["name"].startswith("com.yuan.malladmin.export."):
                continue
            entry = {"module": module, "name": report.attrib["name"],
                     **{key: int(report.attrib.get(key, 0)) for key in ("tests", "failures", "errors", "skipped")},
                     "report_sha256": sha(path.read_bytes())}
            if entry["failures"] or entry["errors"] or entry["skipped"]:
                raise RuntimeError("Evidence includes failed/skipped tests")
            evidence["tests"].append(entry)
    total = sum(t["tests"] for t in evidence["tests"])
    lab = OUT / "r14-jvm/20261213-102159"
    evidence["lab"] = json.loads((lab / "run.json").read_text(encoding="utf-8-sig"))
    evidence["heap_path"] = inspect(lab / "lab-retained.hprof")
    (lab / "retained-root-path.json").write_text(json.dumps(evidence["heap_path"], ensure_ascii=False, indent=2), encoding="utf-8")
    evidence["lab_sha256"] = {p.name: sha(p.read_bytes()) for p in lab.iterdir() if p.is_file()}
    report_text = f"""# R14实现与验收报告\n\n日期：{STAMP}。实现文件清单{len(files)}份；本轮已运行{total}项离线检查，失败0、错误0、跳过0。\n\n- auth全部测试、gateway全部测试及admin导出相关回归通过；新增R14检查30项，其余为既有回归。\n- 独立JVM学习程序：2线程等待、4任务排队；保留16MiB，释放后对应对象消失；子进程退出码0。\n- 实际实验目录：`mall-admin/target/verification/r14-jvm/20261213-102159`，含线程栈、GC、直方图、HPROF及解析路径。\n- R10/R11原文摘要保持，旧任务及周计划保留；R14写入原手册12.8—12.9。\n- 未执行真实mall登录/导出请求、真实Redis Lua、多网关或实际业务压测；这些仍为待执行，不宣称运行验收完成。\n- 详细文件摘要、测试报告摘要及实验产物摘要：`mall-admin/target/verification/r14-evidence.json`。\n\n{evidence['heap_path']['root_path']}\n\n完整运行步骤见全流程理解第8节，真实结果填写运行验收记录。\n"""
    (ROOT / "docs/r14/R14-验收报告.md").write_text(report_text, encoding="utf-8")
    parts = [f"\n<!-- BEGIN_R14_IMPLEMENTATION -->\n### 12.8 R14完整实现：服务保护、指标与JVM证据\n\n日期：{STAMP}。代码与离线/独立实验完成；真实运行验收待学习者执行。全部{len(files)}份新增或变更文件按编写关系归档，未改动前面的R13快照和周任务。\n\n"]
    parts.append("| 顺序 | 文件 | 作用及调用关系 |\n|---|---|---|\n")
    for i, relative in enumerate(files, 1):
        parts.append(f"| {i} | `{relative}` | {note(relative)} |\n")
    for i, relative in enumerate(files, 1):
        data = (ROOT / relative).read_bytes()
        body = data.decode("utf-8-sig")
        fence = "`" * max(3, max((len(m.group()) for m in re.finditer(r"`{3,}", body)), default=0) + 1)
        language = {".java":"java", ".xml":"xml", ".properties":"properties", ".lua":"lua", ".ps1":"powershell", ".py":"python", ".yml":"yaml", ".http":"http", ".md":"markdown"}.get(Path(relative).suffix, "text")
        parts.append(f"\n#### 12.8.{i} `{relative}`\n\n{note(relative)}\n\n<!-- R14_SOURCE {relative} SHA256 {sha(data)} -->\n{fence}{language}\n{body.rstrip()}\n{fence}\n")
    parts.append(f"\n#### 12.8.{len(files)+1} 验收证据与保留边界\n\n{report_text}\n")
    lesson = (ROOT / "docs/r14/全流程理解.md").read_text(encoding="utf-8")
    rebased = re.sub(r"(?m)^(#{1,6}) ", lambda m: "##" + m.group(1) + " ", lesson)
    parts.append("\n### 12.9 R14连续全流程理解：先知识点，再代码与执行关系\n\n<!-- BEGIN_R14_FULL_EXPLANATION -->\n" + rebased + "\n<!-- END_R14_FULL_EXPLANATION -->\n<!-- END_R14_IMPLEMENTATION -->\n\n")
    insert = "".join(parts).encode("utf-8")
    anchor = "## 13. 部署文件：从本机基础设施到全容器".encode("utf-8")
    if original.count(anchor) != 1:
        raise RuntimeError("Deployment anchor not unique")
    old_row = "| R14 | 超时/隔离/熔断＋指标/JVM证据 | 保护契约、慢点/内存定位，IMP-17、W13/14实践 | 未开始 |".encode("utf-8")
    new_row = "| R14 | 超时/隔离/熔断＋指标/JVM证据 | 保护契约、慢点/内存定位，IMP-17、W13/14实践 | 代码/离线检查及独立JVM实验完成；真实服务故障、Redis及同条件业务压测待验收（12.8—12.9） |".encode("utf-8")
    if original.count(old_row) != 1:
        raise RuntimeError("R14 progress row not unique")
    top = f"> **R14当前进度（12.8—12.9，{STAMP}）：账号核验超时/并发隔离/熔断、可信主体Redis限流、指标及JVM采证代码已写入；{total}项离线检查通过，独立JVM实验有实际产物。真实mall故障、Redis Lua、多实例及业务性能验收仍待执行。**\n\n".encode("utf-8")
    updated = original.replace(anchor, insert + anchor, 1).replace(old_row, new_row, 1)
    first_line_end = updated.index(b"\n") + 1
    updated = updated[:first_line_end] + b"\n" + top + updated[first_line_end:]
    # Reversibility check guarantees every original byte outside the two declared edits survives.
    reverted = updated.replace(b"\n" + top, b"", 1).replace(insert, b"", 1).replace(new_row, old_row, 1)
    if reverted != original:
        raise RuntimeError("Unexpected change to old manual bytes")
    MANUAL.write_bytes(updated)
    evidence["manual_before_sha256"] = sha(original)
    evidence["manual_after_sha256"] = sha(updated)
    evidence["total_tests"] = total
    evidence["original_bytes_preserved_except_progress_row_and_header"] = True
    (OUT / "r14-evidence.json").write_text(json.dumps(evidence, ensure_ascii=False, indent=2), encoding="utf-8")
    print(json.dumps({"files":len(files),"tests":total,"manual_bytes":len(updated),"preserved":archive}, ensure_ascii=False))


if __name__ == "__main__":
    main()
