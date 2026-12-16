package com.kraze.doto.workspace;

import com.kraze.doto.common.exception.ConflictException;
import com.kraze.doto.common.exception.ForbiddenException;
import com.kraze.doto.common.exception.ResourceNotFoundException;
import com.kraze.doto.realtime.RealtimeEvents;
import com.kraze.doto.realtime.RealtimeEvents.WorkspaceEventType;
import com.kraze.doto.realtime.RealtimeEvents.WorkspaceChangedEvent;
import com.kraze.doto.task.TaskRepository;
import com.kraze.doto.task.TaskService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;


@ExtendWith(MockitoExtension.class)
class WorkspaceServiceTest {
    @Mock WorkspaceRepository workspaces;
    @Mock WorkspaceMemberRepository members;
    @Mock TaskRepository tasks;
    @Mock WorkspaceAccessService access;
    @Mock ApplicationEventPublisher events;
    @InjectMocks WorkspaceService service;


    //Setup constructors
    private WorkspaceMember member(Long workspaceId, Long userId, WorkspaceRole role) {
        return new WorkspaceMember(workspaceId, userId, role);
    }

    private Workspace workspace(Long id, String inviteCode) {
        Workspace w = new Workspace();
        w.setId(id);
        w.setName("CoE199");
        w.setInviteCode(inviteCode);
        w.setOwnerId(1L);
        return w;
    }

    @Test
    void createWorkspace_makesTheCreatorTheOwner(){
        when(workspaces.existsByInviteCode(anyString())).thenReturn(false);
        when(workspaces.save(any(Workspace.class))).thenAnswer(inv -> {
            Workspace w = inv.getArgument(0);
            w.setId(10L);
            return w;
        });

        WorkspaceResponse response = service.createWorkspace(1L, new CreateWorkspaceRequest("CoE199", "Capstone project"));

        ArgumentCaptor<WorkspaceMember> captor = ArgumentCaptor.forClass(WorkspaceMember.class);
        verify(members).save(captor.capture());

        assertEquals(10L, captor.getValue().getWorkspaceId());
        assertEquals(1L, captor.getValue().getUserId());
        assertEquals(WorkspaceRole.OWNER, captor.getValue().getRole());

        assertEquals(10L, response.id() );
        assertEquals("CoE199", response.name());
        assertEquals("Capstone project", response.description());
        assertEquals(8, response.inviteCode().length());
        assertEquals(1L, response.ownerId().longValue());
        assertEquals(WorkspaceRole.OWNER, response.myRole());
    }

    @Test
    void joinWorkspace_withInvalidCode_throwsNotFound(){
        when(workspaces.findByInviteCode(anyString())).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.joinWorkspace(1L,new JoinWorkspaceRequest("BADCODE")));
    }

    @Test
    void join_whenAlreadyAMember_throwsConflict(){
        when(workspaces.findByInviteCode("ABC12345")).thenReturn(Optional.of(workspace(10L, "ABC12345")));
        when(members.existsByWorkspaceIdAndUserId(10L, 1L)).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.joinWorkspace(1L,new JoinWorkspaceRequest("ABC12345")));
        verify(members, never()).save(any());
    }

    @Test
    void join_withValidCode_addsMemberAndHidesInviteCode(){
        when(workspaces.findByInviteCode("ABC12345")).thenReturn(Optional.of(workspace(5L, "ABC12345")));
        when(members.existsByWorkspaceIdAndUserId(5L, 2L)).thenReturn(false);

        WorkspaceResponse response = service.joinWorkspace(2L,new JoinWorkspaceRequest("ABC12345"));

        //Event-publishing check
        ArgumentCaptor<WorkspaceChangedEvent> eventCaptor = ArgumentCaptor.forClass(WorkspaceChangedEvent.class);
        verify(events).publishEvent(eventCaptor.capture());
        assertEquals(WorkspaceEventType.MEMBER_JOINED, eventCaptor.getValue().type());
        assertEquals(5L, eventCaptor.getValue().workspaceId());
        assertEquals(2L, eventCaptor.getValue().actorId());
        assertEquals(2L, eventCaptor.getValue().affectedUserId());
        assertEquals(WorkspaceRole.MEMBER, eventCaptor.getValue().role());

        //Saving check
        ArgumentCaptor<WorkspaceMember> serviceCaptor = ArgumentCaptor.forClass(WorkspaceMember.class);
        verify(members).save(serviceCaptor.capture());

        assertEquals(5L, serviceCaptor.getValue().getWorkspaceId());
        assertEquals(2L, serviceCaptor.getValue().getUserId());
        assertEquals(WorkspaceRole.MEMBER, serviceCaptor.getValue().getRole());
        assertEquals(WorkspaceRole.MEMBER, response.myRole());
        assertNull(response.inviteCode());
    }

    @Test
    void changeRole_whenCallerIsNotOwner_isForbidden(){
        when(access.requireRole(5L, 2L, WorkspaceRole.OWNER)).thenThrow(new ForbiddenException("This action requires the OWNER role"));

        assertThrows(ForbiddenException.class, () -> service.changeRole(5L, 2L, 3L, new ChangeRoleRequest(WorkspaceRole.ADMIN)));
    }

    @Test
    void removeMember_memberCanLeaveOnTheirOwn(){
        WorkspaceMember me = member(5L, 2L, WorkspaceRole.MEMBER);
        when(access.requireMember(5L, 2L)).thenReturn(me);
        when(members.findByWorkspaceIdAndUserId(5L, 2L)).thenReturn(Optional.of(me));

        service.removeMember(5L, 2L, 2L);

        //Event-publishing check
        ArgumentCaptor<WorkspaceChangedEvent> eventCaptor = ArgumentCaptor.forClass(WorkspaceChangedEvent.class);
        verify(events).publishEvent(eventCaptor.capture());
        assertEquals(WorkspaceEventType.MEMBER_LEFT, eventCaptor.getValue().type());
        assertEquals(5L, eventCaptor.getValue().workspaceId());
        assertEquals(2L, eventCaptor.getValue().actorId());
        assertEquals(2L, eventCaptor.getValue().affectedUserId());

        //unassigning from task check
        ArgumentCaptor<Long> workspaceCaptor = ArgumentCaptor.forClass(Long.class);
        ArgumentCaptor<Long> userCaptor = ArgumentCaptor.forClass(Long.class);
        verify(tasks).unassignUser(workspaceCaptor.capture(), userCaptor.capture());

        assertEquals(5L, workspaceCaptor.getValue());
        assertEquals(2L, userCaptor.getValue());

        //deletion check
        ArgumentCaptor<WorkspaceMember> memberCaptor = ArgumentCaptor.forClass(WorkspaceMember.class);
        verify(members).delete(memberCaptor.capture());

        WorkspaceMember deletedMember = memberCaptor.getValue();
        assertEquals(5L, deletedMember.getWorkspaceId());
        assertEquals(2L, deletedMember.getUserId());
        assertEquals(WorkspaceRole.MEMBER, deletedMember.getRole());
    }

    @Test
    void removeMember_ownerCannotBeRemoved(){
        WorkspaceMember owner = member(5L, 1L, WorkspaceRole.OWNER);
        when(access.requireMember(5L, 1L)).thenReturn(owner);
        when(members.findByWorkspaceIdAndUserId(5L, 1L)).thenReturn(Optional.of(owner));

        assertThrows(ConflictException.class, () -> service.removeMember(5L, 1L, 1L));
        verify(members, never()).delete(any());
    }

    @Test
    void removeMember_plainMemberCannotRemoveSomeoneElse(){
        when(access.requireMember(5L, 1L)).thenReturn(member(5L, 1L, WorkspaceRole.MEMBER));
        when(members.findByWorkspaceIdAndUserId(5L, 2L)).thenReturn(Optional.of(member(5L, 2L, WorkspaceRole.MEMBER)));;

        assertThrows(ForbiddenException.class, () -> service.removeMember(5L, 1L, 2L));
        verify(members, never()).delete(any());
    }

    @Test
    void removeMember_adminCannotRemoveAnotherAdmin() {
        when(access.requireMember(5L, 2L)).thenReturn(member(5L, 2L, WorkspaceRole.ADMIN));
        when(members.findByWorkspaceIdAndUserId(5L, 3L)).thenReturn(Optional.of(member(5L, 3L, WorkspaceRole.ADMIN)));

        assertThrows(ForbiddenException.class, () -> service.removeMember(5L, 2L, 3L));
        verify(members, never()).delete(any());
    }

    @Test
    void removeMember_adminCanRemoveRegularMember() {
        WorkspaceMember target = member(5L, 3L, WorkspaceRole.MEMBER);
        when(access.requireMember(5L, 2L)).thenReturn(member(5L, 2L, WorkspaceRole.ADMIN));
        when(members.findByWorkspaceIdAndUserId(5L, 3L)).thenReturn(Optional.of(target));

        service.removeMember(5L, 2L, 3L);

        ArgumentCaptor<WorkspaceMember>  serviceCaptor = ArgumentCaptor.forClass(WorkspaceMember.class);
        verify(members).delete(serviceCaptor.capture());
        assertEquals(target.getWorkspaceId(), serviceCaptor.getValue().getWorkspaceId());
        assertEquals(target.getUserId(), serviceCaptor.getValue().getUserId());
        assertEquals(target.getRole(), serviceCaptor.getValue().getRole());
    }
}
