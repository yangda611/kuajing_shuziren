package com.aicontentfactory.infrastructure.repository;

import com.aicontentfactory.domain.publish.model.PublishTask;
import com.aicontentfactory.domain.publish.repository.PublishTaskRepository;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 发布任务仓储实现。
 */
@Repository
@RequiredArgsConstructor
public class PublishTaskRepositoryImpl implements PublishTaskRepository {

    private final PublishTaskMapper publishTaskMapper;

    @Override
    public Optional<PublishTask> findById(Long id) {
        PublishTaskDO d = publishTaskMapper.selectById(id);
        return Optional.ofNullable(d).map(this::toDomain);
    }

    @Override
    public List<PublishTask> findByTraceId(String traceId) {
        List<PublishTaskDO> dos = publishTaskMapper.selectList(
                new LambdaQueryWrapper<PublishTaskDO>().eq(PublishTaskDO::getTraceId, traceId));
        return dos.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public PublishTask save(PublishTask task) {
        PublishTaskDO d = toDO(task);
        if (task.getId() == null) {
            publishTaskMapper.insert(d);
        } else {
            publishTaskMapper.updateById(d);
        }
        return toDomain(d);
    }

    private PublishTask toDomain(PublishTaskDO d) {
        return PublishTask.builder()
                .id(d.getId())
                .traceId(d.getTraceId())
                .composeWorkId(d.getComposeWorkId())
                .publishAccountId(d.getPublishAccountId())
                .publishTitle(d.getPublishTitle())
                .hashtags(d.getHashtags())
                .publishMode(d.getPublishMode())
                .platformPostId(d.getPlatformPostId())
                .status(d.getStatus())
                .failReason(d.getFailReason())
                .build();
    }

    private PublishTaskDO toDO(PublishTask t) {
        PublishTaskDO d = new PublishTaskDO();
        d.setId(t.getId());
        d.setTraceId(t.getTraceId());
        d.setComposeWorkId(t.getComposeWorkId());
        d.setPublishAccountId(t.getPublishAccountId());
        d.setPublishTitle(t.getPublishTitle());
        d.setHashtags(t.getHashtags());
        d.setPublishMode(t.getPublishMode());
        d.setPlatformPostId(t.getPlatformPostId());
        d.setStatus(t.getStatus());
        d.setFailReason(t.getFailReason());
        return d;
    }
}
