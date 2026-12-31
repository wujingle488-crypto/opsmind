package com.opsmind.knowledge.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 知识分块，与向量库中的一条向量一一对应
 */
@Data
@TableName("kb_chunk")
public class KbChunk {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long docId;

    private Integer chunkIndex;

    /** PARENT 父块 / CHILD 子块。检索匹配子块，回答回填父块 */
    private String chunkLevel;

    /** 子块所属父块 ID；父块自身为空 */
    private Long parentId;

    /** 所属章节或 PDF 页标题 */
    private String section;

    private String content;

    private Integer tokenSize;

    /** 向量库中主键，仅子块写入 */
    private String vectorId;

    private LocalDateTime createTime;
}
