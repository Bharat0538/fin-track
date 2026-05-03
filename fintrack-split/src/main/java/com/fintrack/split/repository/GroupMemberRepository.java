package com.fintrack.split.repository;

import com.fintrack.split.entity.GroupMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface GroupMemberRepository extends JpaRepository<GroupMember, GroupMember.GroupMemberId> {
    List<GroupMember> findByIdGroupId(String groupId);
    List<GroupMember> findByIdUserId(String userId);
}
