package com.nexusflow.agent.mapper;

import com.nexusflow.agent.domain.entity.ChatSession;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ChatSessionMapper {
    int insert(ChatSession session);
    int updateTitle(@Param("id") Long id, @Param("title") String title);
    int touchUpdatedAt(@Param("id") Long id);
    int deleteById(@Param("id") Long id);
    ChatSession findById(@Param("id") Long id);
    List<ChatSession> findAllOrderByUpdatedDesc();
}
