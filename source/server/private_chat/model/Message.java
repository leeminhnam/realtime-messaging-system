package private_chat.model;

public class Message {
    private int id;
    private int conversationId;
    private String senderUsername;
    private String content;
    private String sentAt;
    private boolean isRead;
    private boolean isRecalled;
    private boolean isEdited;
    private Integer replyToMessageId;
    private String replyToSender;
    private String replyToSenderFullName;
    private String replyToContent;
    private Boolean replyToRecalled;

    public Message() {
    }

    // Tin mới, chưa có id và sentAt
    public Message(int conversationId, String senderUsername, String content) {
        this.conversationId = conversationId;
        this.senderUsername = senderUsername;
        this.content = content;
        this.isRead = false;
    }

    // Đọc từ CSDL
    public Message(int id, int conversationId, String senderUsername, String content, String sentAt, boolean isRead) {
        this.id = id;
        this.conversationId = conversationId;
        this.senderUsername = senderUsername;
        this.content = content;
        this.sentAt = sentAt;
        this.isRead = isRead;
    }

    public Message(int id, int conversationId, String senderUsername, String content, String sentAt,
            boolean isRead, boolean isRecalled) {
        this(id, conversationId, senderUsername, content, sentAt, isRead);
        this.isRecalled = isRecalled;
    }

    public Message(int id, int conversationId, String senderUsername, String content, String sentAt,
            boolean isRead, boolean isRecalled, boolean isEdited) {
        this(id, conversationId, senderUsername, content, sentAt, isRead, isRecalled);
        this.isEdited = isEdited;
    }

    public Message(int id, int conversationId, String senderUsername, String content, String sentAt,
            boolean isRead, boolean isRecalled, boolean isEdited,
            Integer replyToMessageId, String replyToSender, String replyToSenderFullName,
            String replyToContent, Boolean replyToRecalled) {
        this(id, conversationId, senderUsername, content, sentAt, isRead, isRecalled, isEdited);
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

    public void setId(int id) {
        this.id = id;
    }

    public int getConversationId() {
        return conversationId;
    }

    public void setConversationId(int conversationId) {
        this.conversationId = conversationId;
    }

    public String getSenderUsername() {
        return senderUsername;
    }

    public void setSenderUsername(String senderUsername) {
        this.senderUsername = senderUsername;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getSentAt() {
        return sentAt;
    }

    public void setSentAt(String sentAt) {
        this.sentAt = sentAt;
    }

    public boolean isRead() {
        return isRead;
    }

    public void setRead(boolean read) {
        isRead = read;
    }

    @Override
    public String toString() {
        return "Message{" +
                "id=" + id +
                ", conversationId=" + conversationId +
                ", senderUsername='" + senderUsername + '\'' +
                ", content='" + content + '\'' +
                ", sentAt='" + sentAt + '\'' +
                ", isRead=" + isRead +
                '}';
    }
}
