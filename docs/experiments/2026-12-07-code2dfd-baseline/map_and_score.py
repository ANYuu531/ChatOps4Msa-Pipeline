#!/usr/bin/env python3
"""Map Code2DFD output onto the reference edge sets and score it like DepWeaver's static layer.

Reads  raw/<name>/*_json_architecture.json   (Code2DFD output, one directory per system)
       ../../generalization/truth/<name>.tsv  (reference edge sets: source, target, class, provenance)
Writes results.csv and results.md next to this script.

Scoring reproduces GeneralizationScoreTest (src/test/java/.../Graph/GeneralizationScoreTest.java):
  * an edge is the string "source -> target"; node names must match the truth id exactly;
  * truth rows of class `variant` count neither for nor against (a drawn edge that hits a
    variant row is excluded from both numerator and denominator);
  * every other drawn edge not in the truth is wrong, every other truth row not drawn is missed;
  * P = right / (right + wrong), R = right / scorable truth rows, F1 = harmonic mean.

Two modes are scored, because Code2DFD arrows are DFD *data-flow* direction while the
reference edge sets are *caller -> callee*:
  directed    identical to DepWeaver's scorer (direction must match) — comparable to 表 VI;
  undirected  an edge matches if the truth has the pair in either direction (pairs are
              canonicalised and de-duplicated on both sides) — the benefit of the doubt for
              a DFD tool, since "config -> client" and "client -> config" describe the same
              dependency with the arrow drawn the other way.

Name mapping (applied to every node, never to a single edge):
  N1  name = Code2DFD `name`, stripped and lower-cased.
  N2  external component with a tagged value `URL`  -> host part of that URL
      (github-repository -> github.com, external-website -> api.exchangeratesapi.io);
      external component with a tagged value `Host` -> that host (mail-server -> smtp.gmail.com).
      The reference edge sets name external targets by host, so this is the only way an
      external edge can ever match; it uses only what Code2DFD itself recorded.
  N3  the human actor (external component with stereotype `user_stereotype`) has no
      counterpart in the reference edge sets (there is no edge class for "end user");
      flows that touch it are dropped and counted separately as `user_flows`.
  Nothing else is renamed. In particular Maven artifactIds (TeaStore: tools.descartes.teastore.webui)
  and Code2DFD's own labels (robot-shop: web-app, ecommerce: zipkin-server) are left as they are;
  none of them carries a flow in this run, so no rule was needed and none was invented.

Self-loops drawn by Code2DFD (order -> order) are kept and count as wrong: the tool claimed them.

Class of a drawn flow (for the per-class columns only; it never affects right/wrong), following
truth/README.md: service -> database/broker = data, -> host outside the system = external,
-> config server / registry / gateway / tracing / monitoring / reverse proxy = control, else business.
Node kinds come from Code2DFD's own `type` and `stereotype_instances`.
"""
from __future__ import annotations

import csv
import glob
import json
import os
import sys
from urllib.parse import urlparse

HERE = os.path.dirname(os.path.abspath(__file__))
RAW = os.path.join(HERE, "raw")
TRUTH = os.path.normpath(os.path.join(HERE, "..", "..", "generalization", "truth"))

# System -> which raw directory holds the run that is scored. TeaStore crashed with the full
# profile (HTML extractor, UnicodeDecodeError); the run without the HTML extractor is scored,
# the crash log is kept beside it.
RAW_DIRS = {
    "bank-of-anthos": "bank-of-anthos",
    "ecommerce": "ecommerce",
    "ewolff-k8s": "ewolff-k8s",
    "online-boutique": "online-boutique",
    "piggymetrics": "piggymetrics",
    "robot-shop": "robot-shop",
    "teastore": os.path.join("teastore", "without-html-extractor"),
}

CONTROL_STEREOTYPES = {
    "configuration_server", "service_discovery", "gateway", "tracing_server",
    "monitoring_server", "monitoring_dashboard", "web_server", "web_application",
    "load_balancer_server", "proxy",
}
DATA_STEREOTYPES = {"database", "message_broker"}


def read_truth(name: str) -> dict[str, dict]:
    rows = {}
    with open(os.path.join(TRUTH, name + ".tsv"), encoding="utf-8") as fh:
        for line in fh:
            if not line.strip() or line.startswith("#"):
                continue
            cols = line.rstrip("\n").split("\t")
            src, tgt, cls = cols[0].strip(), cols[1].strip(), cols[2].strip()
            prov = cols[3].strip() if len(cols) > 3 else ""
            rows[f"{src} -> {tgt}"] = {"source": src, "target": tgt, "class": cls, "provenance": prov}
    return rows


def load_code2dfd(name: str) -> dict:
    files = glob.glob(os.path.join(RAW, RAW_DIRS[name], "*_json_architecture.json"))
    if not files:
        return {"microservices": [], "information_flows": [], "external_components": [], "_missing": True}
    with open(files[0], encoding="utf-8") as fh:
        return json.load(fh)


def tagged(node: dict, key: str) -> str | None:
    for tv in node.get("tagged_values") or []:
        if isinstance(tv, (list, tuple)) and len(tv) == 2 and tv[0] == key:
            return str(tv[1])
    return None


def build_nodes(arch: dict) -> dict[str, dict]:
    """Code2DFD name -> {mapped, kind, user}. Rules N1–N3."""
    nodes = {}
    for m in arch.get("microservices", []):
        raw = m["name"]
        st = set(m.get("stereotype_instances") or [])
        if m.get("type") == "database_component" or st & DATA_STEREOTYPES:
            kind = "data"
        elif st & CONTROL_STEREOTYPES:
            kind = "control"
        else:
            kind = "service"
        nodes[raw] = {"mapped": raw.strip().lower(), "kind": kind, "user": False}
    for e in arch.get("external_components", []):
        raw = e["name"]
        st = set(e.get("stereotype_instances") or [])
        mapped = raw.strip().lower()
        url = tagged(e, "URL")
        host = tagged(e, "Host")
        if url:
            mapped = (urlparse(url).hostname or url).lower()
        elif host:
            mapped = host.strip().lower()
        nodes[raw] = {"mapped": mapped, "kind": "external", "user": "user_stereotype" in st}
    return nodes


def classify_flow(sender: dict, receiver: dict) -> str:
    for n in (receiver, sender):
        if n["kind"] == "data":
            return "data"
    for n in (receiver, sender):
        if n["kind"] == "external":
            return "external"
    if receiver["kind"] == "control" or sender["kind"] == "control":
        return "control"
    return "business"


def canon(src: str, tgt: str, undirected: bool) -> str:
    if undirected and tgt < src:
        src, tgt = tgt, src
    return f"{src} -> {tgt}"


def score(name: str, undirected: bool) -> dict:
    truth = read_truth(name)
    arch = load_code2dfd(name)
    nodes = build_nodes(arch)

    truth_by_key: dict[str, dict] = {}
    for key, t in truth.items():
        t = dict(t, key=key)  # keep the reference set's own orientation for printing
        truth_by_key[canon(t["source"], t["target"], undirected)] = t
    scorable = {k for k, t in truth_by_key.items() if t["class"] != "variant"}

    drawn: dict[str, dict] = {}
    user_flows = 0
    for f in arch.get("information_flows", []):
        s = nodes.get(f["sender"]) or {"mapped": f["sender"].strip().lower(), "kind": "service", "user": False}
        r = nodes.get(f["receiver"]) or {"mapped": f["receiver"].strip().lower(), "kind": "service", "user": False}
        if s["user"] or r["user"]:
            user_flows += 1
            continue
        key = canon(s["mapped"], r["mapped"], undirected)
        if key not in drawn:
            drawn[key] = {"raw": f"{f['sender']} -> {f['receiver']}", "class": classify_flow(s, r)}

    right, wrong, variant_hits = [], [], []
    for k in drawn:
        t = truth_by_key.get(k)
        if t is None:
            wrong.append(k)
        elif t["class"] == "variant":
            variant_hits.append(k)
        else:
            right.append(k)
    missed = sorted(k for k in scorable if k not in drawn)

    n_drawn = len(right) + len(wrong)
    p = len(right) / n_drawn if n_drawn else None
    r = len(right) / len(scorable) if scorable else None
    f1 = (2 * p * r / (p + r)) if (p and r) else (0.0 if n_drawn or scorable else None)

    per_class = {}
    for cls in ("business", "data", "external", "control"):
        tot = [k for k, t in truth_by_key.items() if t["class"] == cls]
        hit = [k for k in tot if k in drawn]
        fp = [k for k in wrong if drawn[k]["class"] == cls]
        per_class[cls] = {
            "truth": len(tot), "hit": len(hit), "fp": len(fp),
            "P": (len(hit) / (len(hit) + len(fp))) if (hit or fp) else None,
            "R": (len(hit) / len(tot)) if tot else None,
        }

    return {
        "system": name,
        "services_found": len(arch.get("microservices", [])),
        "flows_raw": len(arch.get("information_flows", [])),
        "user_flows": user_flows,
        "variant_hits": len(variant_hits),
        "drawn": n_drawn, "right": len(right), "wrong": len(wrong), "missed": len(missed),
        "truth_scorable": len(scorable),
        "P": p, "R": r, "F1": f1,
        "wrong_list": [(k, drawn[k]["raw"], drawn[k]["class"]) for k in wrong],
        "missed_list": [(truth_by_key[k]["key"], truth_by_key[k]["class"], truth_by_key[k]["provenance"]) for k in missed],
        "right_list": [(truth_by_key[k]["key"], drawn[k]["raw"]) for k in right],
        "per_class": per_class,
    }


def fmt(x) -> str:
    return "—" if x is None else f"{x:.2f}"


def totals(rows: list[dict]) -> dict:
    drawn = sum(r["drawn"] for r in rows)
    right = sum(r["right"] for r in rows)
    wrong = sum(r["wrong"] for r in rows)
    missed = sum(r["missed"] for r in rows)
    truth = sum(r["truth_scorable"] for r in rows)
    p = right / drawn if drawn else None
    rc = right / truth if truth else None
    f1 = 2 * p * rc / (p + rc) if (p and rc) else 0.0
    return {"system": "micro（總和）", "drawn": drawn, "right": right, "wrong": wrong, "missed": missed,
            "truth_scorable": truth, "P": p, "R": rc, "F1": f1,
            "services_found": sum(r["services_found"] for r in rows),
            "flows_raw": sum(r["flows_raw"] for r in rows), "user_flows": sum(r["user_flows"] for r in rows),
            "variant_hits": sum(r["variant_hits"] for r in rows)}


def macro(rows: list[dict], label: str) -> dict:
    # P undefined (nothing drawn) is counted as 0 — stated in README; the alternative
    # (average over systems that produced flows) is reported in results.md as well.
    n = len(rows)
    p = sum((r["P"] or 0.0) for r in rows) / n
    rc = sum((r["R"] or 0.0) for r in rows) / n
    f1 = sum((r["F1"] or 0.0) for r in rows) / n
    return {"system": label, "drawn": "", "right": "", "wrong": "", "missed": "", "truth_scorable": "",
            "P": p, "R": rc, "F1": f1, "services_found": "", "flows_raw": "", "user_flows": "", "variant_hits": ""}


def main() -> None:
    systems = sorted(RAW_DIRS)
    out_rows = []
    md = ["# Code2DFD 對七個系統參考邊集的一致度（程式計分）", "",
          "由 `map_and_score.py` 產生：讀 `raw/<name>/*_json_architecture.json` 與 `docs/generalization/truth/<name>.tsv`，",
          "`variant` 類不計。P = 對的 / 工具畫的，R = 對的 / 參考邊集（非 variant），F1 = 調和平均。",
          "「畫了」已排除碰到人類 `user` 節點的流（另列於「使用者流」欄）。", ""]
    details = []
    for mode, undirected in (("directed", False), ("undirected", True)):
        rows = [score(s, undirected) for s in systems]
        tot = totals(rows)
        mac = macro(rows, "macro（七系統平均，沒畫＝P 0）")
        produced = [r for r in rows if r["drawn"]]
        mac2 = macro(produced, f"macro（只算有畫出邊的 {len(produced)} 個系統）")
        title = ("有方向（與 DepWeaver 表 VI 的計分規則相同）" if not undirected
                 else "不分方向（DFD 箭頭是資料流向，配對不計方向）")
        md += [f"## {mode}：{title}", "",
               "| 系統 | 找到服務 | 原始流 | 使用者流 | 畫了 | 對 | 錯 | 漏 | 參考邊 | P | R | F1 | business R | data R | external R | control R |",
               "|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|"]
        for r in rows:
            pc = r["per_class"]
            md.append(f"| {r['system']} | {r['services_found']} | {r['flows_raw']} | {r['user_flows']} | {r['drawn']} | {r['right']} | {r['wrong']} | {r['missed']} | {r['truth_scorable']} | "
                      f"{fmt(r['P'])} | {fmt(r['R'])} | {fmt(r['F1'])} | "
                      f"{pc['business']['hit']}/{pc['business']['truth']} | {pc['data']['hit']}/{pc['data']['truth']} | "
                      f"{pc['external']['hit']}/{pc['external']['truth']} | {pc['control']['hit']}/{pc['control']['truth']} |")
            out_rows.append({"mode": mode, **{k: r[k] for k in ("system", "services_found", "flows_raw", "user_flows", "variant_hits", "drawn", "right", "wrong", "missed", "truth_scorable")},
                             "P": fmt(r["P"]), "R": fmt(r["R"]), "F1": fmt(r["F1"])})
        for t in (tot, mac, mac2):
            md.append(f"| **{t['system']}** | {t['services_found']} | {t['flows_raw']} | {t['user_flows']} | {t['drawn']} | {t['right']} | {t['wrong']} | {t['missed']} | {t['truth_scorable']} | "
                      f"**{fmt(t['P'])}** | **{fmt(t['R'])}** | **{fmt(t['F1'])}** | | | | |")
            out_rows.append({"mode": mode, **{k: t[k] for k in ("system", "services_found", "flows_raw", "user_flows", "variant_hits", "drawn", "right", "wrong", "missed", "truth_scorable")},
                             "P": fmt(t["P"]), "R": fmt(t["R"]), "F1": fmt(t["F1"])})
        md.append("")

        details.append(f"## 逐條清單（{mode}）")
        for r in rows:
            details.append(f"\n### {r['system']}（{mode}）")
            if r["right_list"]:
                details.append("\n對（Code2DFD 原始流向 → 對應後的邊）：")
                details += [f"- {k}  ·  原始 `{raw}`" for k, raw in r["right_list"]]
            if r["wrong_list"]:
                details.append("\n錯（工具畫了、參考邊集沒有）：")
                details += [f"- {k}  ·  原始 `{raw}`  ·  類別判定 {cls}" for k, raw, cls in r["wrong_list"]]
            if r["missed_list"]:
                details.append("\n漏（參考邊集有、工具沒畫）：")
                details += [f"- {k}  ·  {cls}  ·  {prov}" for k, cls, prov in r["missed_list"]]
            if not r["right_list"] and not r["wrong_list"]:
                details.append("\nCode2DFD 沒有畫出任何可計分的邊。")
    md += details

    with open(os.path.join(HERE, "results.md"), "w", encoding="utf-8") as fh:
        fh.write("\n".join(md) + "\n")
    with open(os.path.join(HERE, "results.csv"), "w", encoding="utf-8", newline="") as fh:
        w = csv.DictWriter(fh, fieldnames=list(out_rows[0].keys()))
        w.writeheader()
        w.writerows(out_rows)
    print("\n".join(md[:60]))


if __name__ == "__main__":
    sys.exit(main())
