package com.opsmind.knowledge.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 知识文档：既包括上传的企业手册，也包括 AI 沉淀的解决方案
 */
@Data
@TableName("kb_document")
public class KbDocument {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String title;

    /** FILE 上传文件 / DIGEST AI 沉淀知识 */
    private String kind;

    private String category;

    private String fileName;

    private String filePath;

    private String fileType;

    private Long fileSize;

    private String content;

    private Integer chunkCount;

    /** PROCESSING / ONLINE / REVIEWING / REJECTED / FAILED */
    private String status;

    private Long sourceTicketId;

    private Long uploaderId;

    private String uploaderName;

    private Long reviewerId;

    private String reviewComment;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
