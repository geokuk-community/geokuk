#!/usr/bin/env python3
"""Stav workflow po sloučení do main: při chybě založí nebo doplní issue, po nápravě ho zavře.

Použití: hlidac_main.py <workflow>...   (id nebo název souboru, např. build.yml)
Prostředí: GH_REPO, GH_TOKEN; BEH = id běhu, který hlídač spustil; ZKOUSKA=true jen vypíše stav.
"""
import json
import os
import subprocess
import sys

REPO = os.environ["GH_REPO"]
ZKOUSKA = os.environ.get("ZKOUSKA") == "true"
NEJVYS_COMMITU = 20


def api(cesta, metoda=None, data=None):
    prikaz = ["gh", "api", "repos/%s/%s" % (REPO, cesta)]
    if metoda:
        prikaz += ["-X", metoda, "--input", "-"]
    vystup = subprocess.run(prikaz, input=json.dumps(data) if data else None, stdout=subprocess.PIPE,
                            check=True, encoding="utf-8").stdout
    return json.loads(vystup)


def chybne_joby(beh):
    """Joby, které selhaly nebo vypršely; job, který nedostal runner (žádný krok), o main nic neříká."""
    joby = api("actions/runs/%d/jobs?per_page=100" % beh["id"])["jobs"]
    return [j for j in joby if j["conclusion"] in ("failure", "timed_out") or (j["conclusion"] == "cancelled" and j["steps"])]


def behy_main(workflow):
    behy = {b["id"]: b for b in api("actions/workflows/%s/runs?branch=main&event=push&per_page=50" % workflow)["workflow_runs"]}
    # Seznam běhů se může opozdit za událostí, která hlídač spustila.
    if os.environ.get("BEH"):
        beh = api("actions/runs/%s" % os.environ["BEH"])
        behy[beh["id"]] = beh
    return sorted((b for b in behy.values() if b["status"] == "completed"), key=lambda b: -b["run_number"])


def vyhodnot(behy):
    """Vrátí (červené běhy od nejnovějšího, poslední zelený běh); běh bez jasného výsledku se přeskočí."""
    cervene = []
    for beh in behy:
        if beh["conclusion"] == "success":
            return cervene, beh
        if beh["conclusion"] in ("failure", "timed_out", "startup_failure"):
            joby = chybne_joby(beh)
            if joby or beh["conclusion"] != "failure":
                cervene.append((beh, joby))
    return cervene, None


def bez_zminek(text):
    return text.replace("@", "@\u200b")


def popis_behu(beh, joby):
    radky = ["[%s](%s) %s" % (beh["head_sha"][:8], beh["html_url"], bez_zminek(beh["display_title"]))]
    for job in joby:
        kroky = ", ".join(k["name"] for k in job["steps"] if k["conclusion"] in ("failure", "timed_out", "cancelled"))
        radky.append("- [%s](%s): %s" % (job["name"], job["html_url"], kroky or job["conclusion"]))
    return "\n".join(radky)


def telo_issue(nazev, cervene, zeleny):
    prvni, posledni = cervene[-1], cervene[0]
    casti = ["%s po sloučení do main končí chybou." % nazev, "**První červený běh:** " + popis_behu(*prvni)]
    if posledni is not prvni:
        casti.append("**Poslední červený běh** (celkem %d): %s" % (len(cervene), popis_behu(*posledni)))
    if zeleny:
        casti.append("**Poslední zelený běh:** " + popis_behu(zeleny, []))
        commity = api("compare/%s...%s" % (zeleny["head_sha"], prvni[0]["head_sha"]))["commits"]
        radky = ["- %s %s" % (c["sha"][:8], bez_zminek(c["commit"]["message"].splitlines()[0])) for c in commity[-NEJVYS_COMMITU:]]
        casti.append("**Sloučeno mezi nimi** (%d):\n%s" % (len(commity), "\n".join(radky)))
    casti.append("Issue se zavře samo, až běh po sloučení projde.")
    return "\n\n".join(casti)


def najdi_issue(titulek):
    # Jen issue založené workflow, ne stejně pojmenované od někoho jiného.
    for issue in api("issues?state=open&creator=github-actions%5Bbot%5D&per_page=100"):
        if issue["title"] == titulek and "pull_request" not in issue:
            return issue["number"]
    return None


def zpracuj(workflow):
    behy = behy_main(workflow)
    cervene, zeleny = vyhodnot(behy)
    if not cervene and not zeleny:
        print("### %s: bez jasného výsledku\n" % workflow)
        return
    nazev = behy[0]["name"]
    titulek = "%s na main je červený" % nazev
    cislo = najdi_issue(titulek)
    if cervene:
        telo = telo_issue(nazev, cervene, zeleny)
        print("### %s\n\n%s\n" % (titulek, telo))
        if ZKOUSKA:
            return
        if cislo:
            api("issues/%d" % cislo, "PATCH", {"body": telo})
        else:
            api("issues", "POST", {"title": titulek, "body": telo})
    else:
        print("### %s na main je zelený\n\n%s\n" % (nazev, popis_behu(zeleny, [])))
        if cislo and not ZKOUSKA:
            api("issues/%d/comments" % cislo, "POST", {"body": "%s na main prošel: %s" % (nazev, popis_behu(zeleny, []))})
            api("issues/%d" % cislo, "PATCH", {"state": "closed", "state_reason": "completed"})


for w in sys.argv[1:]:
    zpracuj(w)
