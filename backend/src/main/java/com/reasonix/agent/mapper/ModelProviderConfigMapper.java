package com.reasonix.agent.mapper;

import com.reasonix.agent.domain.entity.ModelProviderConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ModelProviderConfigMapper {
    int insert(ModelProviderConfig config);
    int update(ModelProviderConfig config);
    int deleteById(@Param("id") Long id);
    ModelProviderConfig findById(@Param("id") Long id);
    ModelProviderConfig findByName(@Param("name") String name);
    ModelProviderConfig findDefault();
    List<ModelProviderConfig> findAll();
    int clearDefault();
    int setDefault(@Param("id") Long id);
}
