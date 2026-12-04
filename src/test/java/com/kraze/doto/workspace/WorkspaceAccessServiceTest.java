package com.kraze.doto.workspace;

import com.kraze.doto.common.exception.ForbiddenException;
import com.kraze.doto.common.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WorkspaceAccessServiceTest {
    @Mock WorkspaceRepository workspaces;
    @Mock WorkspaceMemberRepository members;
    @InjectMocks WorkspaceAccessService access;

    @Test
    void requireMember_whenWorkspaceDoesNotExist_throwsNotFound(){
        when(workspaces.existsById(1L)).thenReturn(false);

        assertThrows(ResourceNotFoundException.class, () -> access.requireMember(1L, 42L));
    }

    @Test
    void requireMember_whenUserIsNotAMember_throwsForbidden(){
        when(workspaces.existsById(1L)).thenReturn(true);
        when(members.findByWorkspaceIdAndUserId(1L, 42L)).thenReturn(Optional.empty());

        assertThrows(ForbiddenException.class, () -> access.requireMember(1L, 42L));
    }

    @Test
    void requireMember_whenUserIsAMember_returnsMembership(){
        WorkspaceMember member = new WorkspaceMember(1L, 42L, WorkspaceRole.MEMBER);
        when(workspaces.existsById(1L)).thenReturn(true);
        when(members.findByWorkspaceIdAndUserId(1L, 42L)).thenReturn(Optional.of(member));

        assertSame(member, access.requireMember(1L, 42L));
    }

    @Test
    void requireRole_whenRoleIsTooLow_throwsForbidden(){
        when(workspaces.existsById(1L)).thenReturn(true);
        when(members.findByWorkspaceIdAndUserId(1L, 42L))
                .thenReturn(Optional.of(new WorkspaceMember(1L, 42L, WorkspaceRole.MEMBER)));

        assertThrows(ForbiddenException.class, () -> access.requireRole(1L, 42L, WorkspaceRole.ADMIN));
    }

    @Test
    void requireRole_whenRoleIsHighEnough_passes() {
        when(workspaces.existsById(1L)).thenReturn(true);
        when(members.findByWorkspaceIdAndUserId(1L, 42L))
                .thenReturn(Optional.of(new WorkspaceMember(1L, 42L, WorkspaceRole.OWNER)));

        assertDoesNotThrow(() -> access.requireRole(1L, 42L, WorkspaceRole.ADMIN));
    }
}
