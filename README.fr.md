# SIP Netty Spring Boot

Une implémentation haute performance de la pile de protocoles SIP basée sur Java 17+, Netty et Spring Boot.

[![Build Status](https://img.shields.io/badge/build-passing-brightgreen)]()
[![Java Version](https://img.shields.io/badge/Java-17%2B-blue)]()
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2%2B-green)]()
[![License](https://img.shields.io/badge/License-MIT-yellow)]()

**🌍 Langues**: [English](README.en.md) | [日本語](README.ja.md) | **Français** | [Deutsch](README.de.md) | [한국어](README.ko.md) | [हिन्दी](README.hi.md) | [简体中文](README.md)

---

## Caractéristiques

- **Haute Performance**: Basé sur Netty 4.x I/O non-bloquant, atteignant **10 000+ requêtes/seconde**
- **Faible Latence**: Latence de traitement moyenne **< 1ms**
- **Support Multi-Protocole**: Transports UDP, TCP, WebSocket
- **Intégration Spring Boot**: Auto-configuration, propriétés de configuration, événementiel
- **JDK 17+**: Utilisation des fonctionnalités Java modernes
- **Facile à Utiliser**: Gestionnaires pilotés par annotations, API de construction fluide
- **Support SIP Complet**: INVITE, REGISTER, BYE, ACK, CANCEL, OPTIONS, MESSAGE, et plus

## Métriques de Performance

| Métrique | Valeur | Notes |
|----------|--------|-------|
| Débit | **~10 000+ req/s** | Multi-clients concurrent |
| Latence par Requête | **< 1ms** | Requête OPTIONS |
| Latence P99 | **< 10ms** | Sous forte charge |
| Connexions Simultanées | **10 000+** | TCP/WebSocket |

> Voir le [Rapport de Benchmark](docs/BENCHMARK.md) pour les données de performance détaillées.

## Documentation

| Document | Description |
|----------|-------------|
| [Guide d'Intégration](docs/INTEGRATION_GUIDE.md) | Documentation d'utilisation, référence API, meilleures pratiques |
| [Guide de Développement](docs/DEVELOPMENT_GUIDE.md) | Architecture, développement d'extensions, sujets avancés |
| [Rapport de Benchmark](docs/BENCHMARK.md) | Résultats des tests de performance, recommandations d'optimisation |
| [Guide de Test SIPp](test/sipp/README.md) | Scénarios de tests automatisés et utilisation |

## Démarrage Rapide

### 1. Ajouter la Dépendance

```xml
<dependency>
    <groupId>com.sip</groupId>
    <artifactId>sip-netty-spring-boot</artifactId>
    <version>1.0.0</version>
</dependency>
```

### 2. Activer le Serveur SIP

```java
@SpringBootApplication
@EnableSipServer
public class MyApplication {
    public static void main(String[] args) {
        SpringApplication.run(MyApplication.class, args);
    }
}
```

### 3. Configuration (application.yml)

```yaml
sip:
  server:
    enabled: true
    host: 0.0.0.0
    udp-port: 5060
    tcp-port: 5060
    ws-port: 5066
  transport:
    udp-enabled: true
    tcp-enabled: true
    ws-enabled: false
```

### 4. Traiter les Messages SIP

#### Option 1: Écouteurs d'Événements Spring

```java
@Component
public class MySipHandler {
    
    @Autowired
    private SipServer sipServer;
    
    @EventListener
    public void handleRequest(SipRequestEvent event) {
        SIPRequest request = event.getRequest();
        InetSocketAddress remoteAddress = event.getRemoteAddress();
        String transport = event.getTransport();
        
        if ("INVITE".equals(request.getMethod())) {
            SIPResponse response = SipResponseBuilder.from(request)
                .ok()
                .build();
            sipServer.send(response, remoteAddress, transport);
        }
    }
}
```

#### Option 2: Gestionnaires Pilotés par Annotations

```java
@SipHandler
public class MySipHandler {
    
    @Autowired
    private SipServer sipServer;
    
    @SipMethod("INVITE")
    public void handleInvite(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        sipServer.send(SipResponseBuilder.from(request).trying().build(), remoteAddress, transport);
        sipServer.send(SipResponseBuilder.from(request).ok().build(), remoteAddress, transport);
    }
    
    @SipMethod("REGISTER")
    public void handleRegister(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        sipServer.send(SipResponseBuilder.from(request).ok().build(), remoteAddress, transport);
    }
}
```

## Utilisation du Client SIP

```java
@Autowired
private SipClient sipClient;

public void makeCall() {
    sipClient.start().join();
    
    // Envoyer REGISTER
    SIPResponse response = sipClient.sendRegister(
        "sip:registrar.example.com",
        "sip:user@example.com",
        3600
    ).get();
    
    // Envoyer INVITE
    sipClient.sendInvite("sip:callee@example.com", "sip:caller@example.com", sdpBody)
        .thenAccept(resp -> {
            if (resp.isSuccess()) {
                System.out.println("Appel connecté !");
            }
        });
}
```

## API de Construction

```java
// Construction de requête
SIPRequest request = SipRequestBuilder.invite("sip:bob@biloxi.com")
    .from("sip:alice@atlanta.com")
    .to("sip:bob@biloxi.com")
    .via("192.168.1.1", 5060)
    .sdp(sdpBody)
    .build();

// Construction de réponse
SIPResponse response = SipResponseBuilder.from(request)
    .ok()
    .contact("<sip:server@example.com>")
    .build();

// Analyse d'URI
SipUri uri = SipUri.parse("sip:user@example.com:5060;transport=tcp");
```

## Propriétés de Configuration

| Propriété | Description | Défaut |
|-----------|-------------|--------|
| `sip.server.enabled` | Activer le serveur SIP | `true` |
| `sip.server.host` | Adresse de liaison | `0.0.0.0` |
| `sip.server.udp-port` | Port UDP | `5060` |
| `sip.server.tcp-port` | Port TCP | `5060` |
| `sip.server.ws-port` | Port WebSocket | `5066` |
| `sip.transport.udp-enabled` | Activer UDP | `true` |
| `sip.transport.tcp-enabled` | Activer TCP | `true` |
| `sip.transport.ws-enabled` | Activer WebSocket | `false` |

## Construction et Test

```bash
# Compiler
mvn compile

# Tester
mvn test

# Empaqueter
mvn package

# Lancer le serveur
mvn spring-boot:run
```

## Prérequis

- JDK 17 ou supérieur
- Maven 3.6+
- Spring Boot 3.2+

## État du Projet

- ✅ Implémentation de la pile de protocoles principale
- ✅ Auto-configuration Spring Boot
- ✅ Transports UDP/TCP/WebSocket
- ✅ Traitement des messages événementiel
- ✅ Tests d'intégration et de performance
- 🚧 Support TLS (en cours)
- 🚧 Authentification SIP (en cours)

## Licence

MIT License
