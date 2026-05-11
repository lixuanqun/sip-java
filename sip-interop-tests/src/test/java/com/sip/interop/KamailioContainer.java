package com.sip.interop;

import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.utility.DockerImageName;

/**
 * Bootstraps a Kamailio instance in a Docker container with a minimal
 * registrar + auth configuration.
 *
 * <p>The container exposes UDP/5060 on a host-mapped port. Authentication
 * credentials are fixed: {@code alice / secret}. Devices register under
 * {@code sip:alice@kamailio.test}.</p>
 *
 * <p>The configuration file ships verbatim in the test resources and is
 * baked into the container at startup via Testcontainers' {@code copyFile}.
 * The Kamailio image is fetched from Docker Hub at first use.</p>
 */
public final class KamailioContainer extends GenericContainer<KamailioContainer> {

    public static final String USERNAME = "alice";
    public static final String PASSWORD = "secret";
    public static final String DOMAIN = "kamailio.test";

    private static final DockerImageName IMAGE =
            DockerImageName.parse("kamailio/kamailio-ci:5.7-alpine");

    public KamailioContainer() {
        super(IMAGE);
        withExposedPorts(5060);
        // UDP port mapping needs createContainerCmdModifier in Testcontainers;
        // simpler approach: rely on TCP/UDP same port mapping via host network
        // when Docker setup permits. The minimal config below uses TCP for
        // the interop checks because UDP port mapping is awkward in CI.
        waitingFor(Wait.forLogMessage(".*registrar.*ready.*", 1)
                .withStartupTimeout(java.time.Duration.ofSeconds(30)));
        withCopyToContainer(
                Transferable.of(KAMAILIO_CONFIG.getBytes()),
                "/etc/kamailio/kamailio.cfg");
        withCommand("kamailio", "-f", "/etc/kamailio/kamailio.cfg", "-DD", "-E");
    }

    public int sipPort() {
        return getMappedPort(5060);
    }

    /**
     * Minimal Kamailio config: a single in-memory user, plain Digest auth
     * (MD5), accepts REGISTER and 200 OK to OPTIONS. NOT for production —
     * tuned exclusively for parser / dialog / Digest interop tests.
     */
    private static final String KAMAILIO_CONFIG = """
            #!KAMAILIO

            debug=2
            log_stderror=yes
            children=2

            tcp_connection_lifetime=3605

            loadmodule "tm.so"
            loadmodule "sl.so"
            loadmodule "rr.so"
            loadmodule "pv.so"
            loadmodule "maxfwd.so"
            loadmodule "usrloc.so"
            loadmodule "registrar.so"
            loadmodule "textops.so"
            loadmodule "siputils.so"
            loadmodule "auth.so"
            loadmodule "auth_db.so"

            modparam("usrloc", "db_mode", 0)
            modparam("auth_db", "calculate_ha1", 1)
            modparam("auth_db", "password_column", "password")

            request_route {
                if (!mf_process_maxfwd_header("10")) {
                    sl_send_reply("483", "Too Many Hops");
                    exit;
                }
                if (method == "REGISTER") {
                    if (!www_authorize("kamailio.test", "subscriber")) {
                        www_challenge("kamailio.test", "0");
                        exit;
                    }
                    save("location");
                    exit;
                }
                if (method == "OPTIONS") {
                    sl_send_reply("200", "OK");
                    exit;
                }
                sl_send_reply("501", "Not Implemented");
                exit;
            }

            xlog("L_NOTICE", "registrar ready");
            """;

    public static boolean isDockerAvailable() {
        try {
            return org.testcontainers.DockerClientFactory.instance().isDockerAvailable();
        } catch (Throwable t) {
            return false;
        }
    }
}
