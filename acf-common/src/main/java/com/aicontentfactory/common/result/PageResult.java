package com.aicontentfactory.common.result;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

/**
 * 分页返回体。
 * 继承 Result，复用 code/message 体系，只追加分页字段。
 * 为什么不用 MyBatis-Plus 的 Page 直接返回？——前端不关心 ORM 对象，
 * 只关心 total 和 list 两个字段，保持接口层独立于持久层。
 */
@Getter
@Setter
public class PageResult<T> extends Result<List<T>> {

    /** 总记录数 */
    private long total;

    /** 当前页码 */
    private long pageNo;

    /** 每页条数 */
    private long pageSize;

    /**
     * @param total    总记录数
     * @param pageNo   当前页码
     * @param pageSize 每页条数
     * @param list     当前页数据
     */
    public PageResult(long total, long pageNo, long pageSize, List<T> list) {
        super(0, "ok", list);
        this.total = total;
        this.pageNo = pageNo;
        this.pageSize = pageSize;
    }
}
