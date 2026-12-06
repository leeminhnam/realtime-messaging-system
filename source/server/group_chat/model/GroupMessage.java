package group_chat.model;

public class GroupMessage {
    private int id;
    private int groupId;
    private String senderUsername;
    private String senderFullName;
    private String content;
    private String sentAt;
    private boolean isRecalled;
    private boolean isEdited;
    private Integer replyToMessageId;
    private String replyToSender;
    private String replyToSenderFullName;
    private String replyToContent;
    private Boolean replyToRecalled;

    public GroupMessage(int id, int groupId, String senderUsername, String senderFullName, String content,
            String sentAt) {
        this.id = id;
        this.groupId = groupId;
        this.senderUsername = senderUsername;
        this.senderFullName = senderFullName;
        this.content = content;
        this.sentAt = sentAt;
    }

    public GroupMessage(int id, int groupId, String senderUsername, String senderFullName, String content,
            String sentAt, boolean isRecalled) {
        this(id, groupId, senderUsername, senderFullName, content, sentAt);
        this.isRecalled = isRecalled;
    }

    public GroupMessage(int id, int groupId, String senderUsername, String senderFullName, String content,
            String sentAt, boolean isRecalled, boolean isEdited) {
        this(id, groupId, senderUsername, senderFullName, content, sentAt, isRecalled);
        this.isEdited = isEdited;
    }

    public GroupMessage(int id, int groupId, String senderUsername, String senderFullName, String content,
            String sentAt, boolean isRecalled, boolean isEdited,
            Integer replyToMessageId, String replyToSender, String replyToSenderFullName,
            String replyToContent, Boolean replyToRecalled) {
        this(id, groupId, senderUsername, senderFullName, content, sentAt, isRecalled, isEdited);
        this.replyToMessageId = replyToMessageId;
        this.replyToSender = replyToSender;
        this.replyToSenderFullName = replyToSenderFullName;
        this.replyToContent = replyToContent;
        this.replyToRecalled = replyToRecalled;
    }

    public Integer getReplyToMessageId() {
        return replyToMessageId;
    }

    public String getReplyToSender() {
        return replyToSender;
    }

    public String getReplyToSenderFullName() {
        return replyToSenderFullName;
    }

    public String getReplyToContent() {
        return replyToContent;
    }

    public Boolean getReplyToRecalled() {
        return replyToRecalled;
    }

    public boolean isRecalled() {
        return isRecalled;
    }

    public boolean isEdited() {
        return isEdited;
    }

    public int getId() {
        return id;
    }

    public int getGroupId() {
        return groupId;
    }

    public String getSenderUsername() {
        return senderUsername;
    }

    public String getSenderFullName() {
        return senderFullName;
    }

    public String getContent() {
        return content;
    }

    public String getSentAt() {
        return sentAt;
    }
}
