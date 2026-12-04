package com.kraze.doto.workspace;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WorkspaceRoleTest {
    @ParameterizedTest
    @CsvSource({
            "OWNER,  ADMIN,  true",
            "ADMIN,  ADMIN,  true",
            "MEMBER, ADMIN,  false",
            "ADMIN,  OWNER,  false",
            "MEMBER, MEMBER, true"
    })
    void atLeast_comparesRoleLevels(WorkspaceRole actual, WorkspaceRole required, boolean expected) {
        assertEquals(expected, actual.atLeast(required));
    }
}
