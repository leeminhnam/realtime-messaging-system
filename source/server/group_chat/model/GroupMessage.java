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
