package com.autoxpress.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import org.junit.jupiter.api.Test;

class UtilTest {

    @Test
    void emptyTextBecomesNull() {
        assertThat(Text.blankToNull("   ")).isNull();
        assertThat(Text.blankToNull(null)).isNull();
        assertThat(Text.blankToNull("  Kato ")).isEqualTo("Kato");
    }

    @Test
    void readsTheFriendlyMessageOfABusinessRuleError() {
        SQLException rule = new SQLException(
                "ERROR: Only 3 unit(s) of \"Tire\" in stock, but 9 requested\n  Where: PL/pgSQL function", "AX001");
        RuntimeException wrapped = new RuntimeException("wrapper", rule);
        assertThat(DbErrors.businessMessage(wrapped))
                .isEqualTo("Only 3 unit(s) of \"Tire\" in stock, but 9 requested");
    }

    @Test
    void otherDatabaseErrorsAreNotTreatedAsBusinessRules() {
        assertThat(DbErrors.businessMessage(new SQLException("duplicate key", "23505"))).isNull();
    }
}
