"""Místní náhražka GitHubu pro zkoušku aktualizace: HTTPS proxy, která za api.github.com a github.com sama odpovídá, jiné servery odmítne.

Program se k ní dostane vlastnostmi Javy z java_prepinace(); certifikát pro oba servery vzniká při spuštění a platí jen pro tuto zkoušku.
"""
import hashlib
import json
import os
import socketserver
import ssl
import subprocess
import threading

SERVERY = ("api.github.com", "github.com")
REPO = "geokuk-community/geokuk"
KATALOG = "/geokuk-community/geokuk-maps/releases/latest/download/layers.json"


class FalesnyGithub:
    def __init__(self, slozka, verze, soubory, katalog):
        """soubory = {jméno souboru vydání: obsah}, katalog = obsah layers.json."""
        os.makedirs(slozka, exist_ok=True)
        self.pozadavky = []
        self.soubory = {"/%s/releases/download/v%s/%s" % (REPO, verze, n): o for n, o in soubory.items()}
        for n, o in list(self.soubory.items()):
            self.soubory[n + ".sha256"] = ("%s  %s\n" % (hashlib.sha256(o).hexdigest(), n.rsplit("/", 1)[1])).encode()
        self.soubory["/repos/%s/releases/latest" % REPO] = json.dumps({"tag_name": "v" + verze}).encode()
        self.soubory[KATALOG] = katalog
        klic, cert = os.path.join(slozka, "klic.pem"), os.path.join(slozka, "cert.pem")
        self.duvera = os.path.join(slozka, "duvera.p12")
        subprocess.run(["openssl", "req", "-x509", "-newkey", "rsa:2048", "-nodes", "-days", "2", "-keyout", klic, "-out", cert, "-config", self._nastaveni(slozka)],
                       check=True, capture_output=True)
        subprocess.run(["keytool", "-importcert", "-noprompt", "-alias", "zkouska", "-file", cert, "-keystore", self.duvera, "-storetype", "PKCS12", "-storepass", "zkouska"],
                       check=True, capture_output=True)
        self.tls = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
        self.tls.load_cert_chain(cert, klic)
        github = self

        class Spojeni(socketserver.BaseRequestHandler):
            def handle(self):
                github._obsluz(self.request)

        class Server(socketserver.ThreadingTCPServer):
            daemon_threads = True

        self.server = Server(("127.0.0.1", 0), Spojeni)
        self.port = self.server.server_address[1]
        threading.Thread(target=self.server.serve_forever, daemon=True).start()

    @staticmethod
    def _nastaveni(slozka):
        cesta = os.path.join(slozka, "openssl.cnf")
        with open(cesta, "w", encoding="ascii") as f:
            f.write("[req]\nprompt=no\ndistinguished_name=dn\nx509_extensions=ext\n[dn]\nCN=zkouska aktualizace\n"
                    "[ext]\nbasicConstraints=critical,CA:TRUE\nsubjectAltName=%s\n" % ",".join("DNS:" + s for s in SERVERY))
        return cesta

    def java_prepinace(self):
        proxy = " ".join("-D%s.proxyHost=127.0.0.1 -D%s.proxyPort=%d" % (p, p, self.port) for p in ("http", "https"))
        return ('%s -Dhttp.nonProxyHosts=localhost|127.0.0.1 "-Djavax.net.ssl.trustStore=%s" -Djavax.net.ssl.trustStoreType=PKCS12 -Djavax.net.ssl.trustStorePassword=zkouska'
                % (proxy, self.duvera))

    def pocet(self, konec_cesty):
        return sum(1 for p in self.pozadavky if p.endswith(konec_cesty))

    @staticmethod
    def _hlavicka(spojeni):
        """První řádek požadavku, nebo None, když klient spojení zavřel."""
        data = b""
        while b"\r\n\r\n" not in data:
            kus = spojeni.recv(65536)
            if not kus:
                return None
            data += kus
        return data.split(b"\r\n", 1)[0].decode("latin-1").split(" ")

    def _obsluz(self, spojeni):
        try:
            radek = self._hlavicka(spojeni)
            if not radek:
                return
            if radek[0] != "CONNECT" or radek[1] not in [s + ":443" for s in SERVERY]:
                spojeni.sendall(b"HTTP/1.1 502 Bad Gateway\r\nContent-Length: 0\r\nConnection: close\r\n\r\n")
                return
            spojeni.sendall(b"HTTP/1.1 200 OK\r\n\r\n")
            with self.tls.wrap_socket(spojeni, server_side=True) as tls:
                radek = self._hlavicka(tls)
                if not radek:
                    return
                self.pozadavky.append(radek[1])
                telo = self.soubory.get(radek[1])
                stav = "404 Not Found" if telo is None else "200 OK"
                telo = telo or b""
                tls.sendall(("HTTP/1.1 %s\r\nContent-Length: %d\r\nETag: \"zkouska\"\r\nConnection: close\r\n\r\n" % (stav, len(telo))).encode() + telo)
        except OSError as e:
            print("Náhražka GitHubu: %s" % e)
