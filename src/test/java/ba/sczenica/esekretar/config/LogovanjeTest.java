package ba.sczenica.esekretar.config;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import ch.qos.logback.classic.LoggerContext;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

/**
 * BUGOVI.md 27: SLF4J mora naći logback. Sa slf4j-api 1.7 (povuče ga HikariCP) SLF4J pređe na NOP,
 * pa se logs/esekretar.log ne piše.
 */
class LogovanjeTest {

    @Test
    void slf4jKoristiLogback() {
        assertInstanceOf(LoggerContext.class, LoggerFactory.getILoggerFactory());
    }
}
