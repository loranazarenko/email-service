package com.example.emailservice.model;

import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.elasticsearch.annotations.Document;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(indexName = "notifications-2026")
public class EmailEntity {

    @Id
    private String id;

    @Field(type = FieldType.Text)
    private String subject;

    @Field(type = FieldType.Text)
    private String content;

    @Field(type = FieldType.Object)
    private FromInfo from;

    @Field(type = FieldType.Nested, includeInParent = true)
    private List<Recipient> recipients;

    @Field(type = FieldType.Keyword)
    private String status;

    @Field(type = FieldType.Date)
    private Instant timestamp;

    @Field(type = FieldType.Long)
    private Long delayTime;

    @Field(type = FieldType.Integer)
    private Integer attempts;

    @Field(type = FieldType.Date)
    private Instant lastAttemptTime;

    @Field(type = FieldType.Text)
    private String errorMessage;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FromInfo {
        @Field(type = FieldType.Keyword)
        private String email;

        @Field(type = FieldType.Text)
        private String name;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Recipient {
        @Field(type = FieldType.Keyword)
        private String email;
    }
}