package com.fintrack.split.service;

import com.fintrack.auth.entity.User;
import com.fintrack.auth.repository.UserRepository;
import com.fintrack.common.exception.BusinessException;
import com.fintrack.split.dto.GroupMemberResponse;
import com.fintrack.split.dto.GroupRequest;
import com.fintrack.split.dto.GroupResponse;
import com.fintrack.split.entity.Group;
import com.fintrack.split.entity.GroupMember;
import com.fintrack.split.repository.GroupMemberRepository;
import com.fintrack.split.repository.GroupRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class GroupService {

    private final GroupRepository groupRepository;
    private final GroupMemberRepository groupMemberRepository;

    @Transactional
    public GroupResponse createGroup(String userId, GroupRequest request) {
        String inviteCode = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        
        Group group = Group.builder()
                .name(request.getName())
                .description(request.getDescription())
                .createdBy(userId)
                .inviteCode(inviteCode)
                .currency(request.getCurrency() != null ? request.getCurrency() : "USD")
                .isActive(true)
                .build();

        Group savedGroup = groupRepository.save(group);

        // Add creator as member
        GroupMember member = GroupMember.builder()
                .id(new GroupMember.GroupMemberId(savedGroup.getId(), userId))
                .nickname("Admin")
                .isActive(true)
                .build();
        groupMemberRepository.save(member);

        return mapToResponse(savedGroup);
    }

    @Transactional
    public GroupResponse joinGroup(String userId, String inviteCode) {
        Group group = groupRepository.findByInviteCode(inviteCode)
                .orElseThrow(() -> new BusinessException("GROUP_NOT_FOUND", "Invalid invite code"));

        if (!group.getIsActive()) {
            throw new BusinessException("GROUP_INACTIVE", "This group is no longer active");
        }

        if (groupMemberRepository.existsById(new GroupMember.GroupMemberId(group.getId(), userId))) {
            throw new BusinessException("ALREADY_MEMBER", "You are already a member of this group");
        }

        GroupMember member = GroupMember.builder()
                .id(new GroupMember.GroupMemberId(group.getId(), userId))
                .isActive(true)
                .build();
        groupMemberRepository.save(member);

        return mapToResponse(group);
    }

    public List<GroupResponse> getUserGroups(String userId) {
        return groupMemberRepository.findByIdUserId(userId).stream()
                .map(member -> groupRepository.findById(member.getId().getGroupId()).orElse(null))
                .filter(group -> group != null && group.getIsActive())
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public GroupResponse getGroupDetails(String groupId, String userId) {
        validateMembership(groupId, userId);
        Group group = groupRepository.findById(groupId)
                .orElseThrow(() -> new BusinessException("GROUP_NOT_FOUND", "Group not found"));
        return mapToResponse(group);
    }

    public void validateMembership(String groupId, String userId) {
        if (!groupMemberRepository.existsById(new GroupMember.GroupMemberId(groupId, userId))) {
            throw new BusinessException("UNAUTHORIZED_ACCESS", "You are not a member of this group");
        }
    }

    private GroupResponse mapToResponse(Group group) {
        List<GroupMemberResponse> members = groupMemberRepository.findByIdGroupId(group.getId()).stream()
                .map(m -> GroupMemberResponse.builder()
                        .userId(m.getId().getUserId())
                        .nickname(m.getNickname())
                        .joinedAt(m.getJoinedAt())
                        .isActive(m.getIsActive())
                        .build())
                .collect(Collectors.toList());

        return GroupResponse.builder()
                .id(group.getId())
                .name(group.getName())
                .description(group.getDescription())
                .createdBy(group.getCreatedBy())
                .inviteCode(group.getInviteCode())
                .currency(group.getCurrency())
                .isActive(group.getIsActive())
                .createdAt(group.getCreatedAt())
                .members(members)
                .build();
    }
}
