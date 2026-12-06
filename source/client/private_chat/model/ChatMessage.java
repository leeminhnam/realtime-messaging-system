package private_chat.model;

import com.google.gson.JsonObject;
import file_notification.model.MediaContent;

public class ChatMessage {
    private int id;
    private int conversationId;
    private String sender;
    private String senderName;
    private String receiver;
    private String content;
    private String sentAt;
    private boolean isMine;
    private boolean isRead;
    private boolean isRecalled;
    private boolean isEdited;
    private int replyToMessageId;
    private String replyToSender;
    private String replyToSenderName;
    private String replyToContent;
    private boolean replyToRecalled;
    private boolean replyToIsMine;

    public ChatMessage() {
    }

    public ChatMessage(int id, int conversationId, String sender, String receiver, String content, String sentAt,
            boolean isMine, boolean isRead) {
        this.id = id;
        this.conversationId = conversationId;
        this.sender = sender;
        this.receiver = receiver;
        this.content = content;
        this.sentAt = sentAt;
        this.isMine = isMine;
        this.isRead = isRead;
    }

    // Đổi JSON Server trả về thành ChatMessage, isMine tính theo currentUsername
    public static ChatMessage fromJson(JsonObject json, String currentUsername) {
        if (json == null) {
            return null;
        }

        int id = json.has("id") && !json.get("id").isJsonNull() ? json.get("id").getAsInt() : 0;
        int convId = json.has("conversationId") && !json.get("conversationId").isJsonNull()
                ? json.get("conversationId").getAsInt()
                : 0;

        String sender = "";
        if (json.has("sender") && !json.get("sender").isJsonNull()) {
            sender = json.get("sender").getAsString();
        } else if (json.has("senderUsername") && !json.get("senderUsername").isJsonNull()) {
            sender = json.get("senderUsername").getAsString();
        }

        String receiver = json.has("receiver") && !json.get("receiver").isJsonNull()
                ? json.get("receiver").getAsString()
                : "";
        String content = json.has("content") && !json.get("content").isJsonNull()
                ? json.get("content").getAsString()
                : "";
        String sentAt = json.has("sentAt") && !json.get("sentAt").isJsonNull()
                ? json.get("sentAt").getAsString()
                : "";
        boolean isRead = json.has("isRead") && !json.get("isRead").isJsonNull() && json.get("isRead").getAsBoolean();

        boolean isMine = sender.equalsIgnoreCase(currentUsername);

        ChatMessage msg = new ChatMessage(id, convId, sender, receiver, content, sentAt, isMine, isRead);
        msg.isRecalled = json.has("isRecalled") && !json.get("isRecalled").isJsonNull()
                && json.get("isRecalled").getAsBoolean();
        msg.isEdited = json.has("isEdited") && !json.get("isEdited").isJsonNull()
                && json.get("isEdited").getAsBoolean();
        // Họ tên người gửi, chỉ tin nhắn nhóm mới có
        if (json.has("senderFullName") && !json.get("senderFullName").isJsonNull()) {
            msg.senderName = json.get("senderFullName").getAsString();
        }
        // Thông tin tin nhắn được trả lời (nếu có)
        if (!msg.isRecalled && json.has("replyToMessageId") && !json.get("replyToMessageId").isJsonNull()) {
            int replyId = json.get("replyToMessageId").getAsInt();
            if (replyId > 0) {
                msg.replyToMessageId = replyId;
                msg.replyToSender = json.has("replyToSender") && !json.get("replyToSender").isJsonNull()
                        ? json.get("replyToSender").getAsString()
                        : "";
                msg.replyToSenderName = json.has("replyToSenderFullName") && !json.get("replyToSenderFullName").isJsonNull()
                        ? json.get("replyToSenderFullName").getAsString()
                        : "";
                msg.replyToRecalled = json.has("replyToRecalled") && !json.get("replyToRecalled").isJsonNull()
                        && json.get("replyToRecalled").getAsBoolean();
                msg.replyToContent = msg.replyToRecalled
                        ? ""
                        : (json.has("replyToContent") && !json.get("replyToContent").isJsonNull()
                                ? json.get("replyToContent").getAsString()
                                : "");
                msg.replyToIsMine = currentUsername != null && !msg.replyToSender.isEmpty()
                        && msg.replyToSender.equalsIgnoreCase(currentUsername);
            }
        }
        return msg;
    }

    // Tạo chuỗi xem trước gọn gàng cho cả tin nhắn chữ và tin nhắn media
    public static String formatContentPreview(String content, int maxLength) {
        if (content == null || content.isEmpty()) {
            return "";
        }
        MediaContent media = MediaContent.parse(content);
        String text;
        if (media != null && media.isMedia()) {
            String prefix;
            if (media.isImage()) prefix = "[Hình ảnh] ";
            else if (media.isAudio()) prefix = "[Tin nhắn thoại]";
            else if (media.isVideo()) prefix = "[Video] ";
            else prefix = "[Tệp] ";

            if (media.isAudio()) {
                text = prefix + " (" + media.getFormattedDuration() + ")";
            } else {
                String fileName = media.getFileName() != null ? media.getFileName() : "";
                text = prefix + fileName;
            }
        } else {
            text = content.replace('\r', ' ').replace('\n', ' ').trim();
        }
        if (maxLength > 3 && text.length() > maxLength) {
            return text.substring(0, maxLength - 3) + "...";
        }
        return text;
    }

    // Ưu tiên họ tên, không có thì dùng username
    public void setSenderName(String senderName) {
        this.senderName = senderName;
    }

    public String getSenderName() {
        return senderName != null && !senderName.isEmpty() ? senderName : sender;
    }

    // Chỉ lấy giờ:phút, ví dụ 15:30
    public String getFormattedTime() {
        if (sentAt == null || sentAt.trim().isEmpty()) {
            return "";
        }
        try {
            // sentAt có dạng yyyy-MM-dd HH:mm:ss
            if (sentAt.contains(" ") && sentAt.length() >= 16) {
                return sentAt.substring(11, 16);
            }
        } catch (Exception ignored) {
        }
        return sentAt;
    }

    // Phần ngày yyyy-MM-dd, dùng để so hai tin có cùng ngày không
    public String getDateKey() {
        if (sentAt == null || sentAt.length() < 10) {
            return "";
        }
        return sentAt.substring(0, 10);
    }

    // Ngày hiển thị trên vạch ngăn: Hôm nay, Hôm qua hoặc dd/MM/yyyy
    public String getFormattedDate() {
        String key = getDateKey();
        try {
            java.time.LocalDate date = java.time.LocalDate.parse(key);
            java.time.LocalDate today = java.time.LocalDate.now();
            if (date.equals(today)) {
                return "Hôm nay";
            }
            if (date.equals(today.minusDays(1))) {
                return "Hôm qua";
            }
            return date.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        } catch (Exception e) {
            return key;
        }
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

    public String getSender() {
        return sender;
    }

    public void setSender(String sender) {
        this.sender = sender;
    }

    public String getReceiver() {
        return receiver;
    }

    public void setReceiver(String receiver) {
        this.receiver = receiver;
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

    public boolean isMine() {
        return isMine;
    }

    public void setMine(boolean mine) {
        isMine = mine;
    }

    public boolean isRecalled() {
        return isRecalled;
    }

    public void recall() {
        isRecalled = true;
        isEdited = false;
        content = "";
        replyToMessageId = 0;
        replyToSender = null;
        replyToSenderName = null;
        replyToContent = null;
        replyToRecalled = false;
        replyToIsMine = false;
    }

    public boolean hasReply() {
        return replyToMessageId > 0;
    }

    public int getReplyToMessageId() {
        return replyToMessageId;
    }

    public String getReplyToSender() {
        return replyToSender != null ? replyToSender : "";
    }

    public String getReplyToSenderName() {
        if (replyToSenderName != null && !replyToSenderName.isEmpty()) {
            return replyToSenderName;
        }
        return getReplyToSender();
    }

    public void setReplyToSenderName(String replyToSenderName) {
        this.replyToSenderName = replyToSenderName;
    }

    public String getReplyToDisplaySender() {
        if (replyToIsMine) {
            return "Bạn";
        }
        String name = getReplyToSenderName();
        return name.isEmpty() ? "Tin nhắn gốc" : name;
    }

    public String getReplyToContent() {
        return replyToContent != null ? replyToContent : "";
    }

    public boolean isReplyToRecalled() {
        return replyToRecalled;
    }

    public boolean isReplyToMine() {
        return replyToIsMine;
    }

    public String getReplyPreviewText(int maxLength) {
        if (replyToRecalled) {
            return "Tin nhắn đã được thu hồi";
        }
        return formatContentPreview(replyToContent, maxLength);
    }

    public void setReplyInfo(int replyToMessageId, String replyToSender, String replyToSenderName,
            String replyToContent, boolean replyToRecalled, boolean replyToIsMine) {
        this.replyToMessageId = replyToMessageId;
        this.replyToSender = replyToSender;
        this.replyToSenderName = replyToSenderName;
        this.replyToContent = replyToRecalled ? "" : replyToContent;
        this.replyToRecalled = replyToRecalled;
        this.replyToIsMine = replyToIsMine;
    }

    public void markReplyTargetRecalled() {
        if (replyToMessageId > 0) {
            replyToRecalled = true;
            replyToContent = "";
        }
    }

    public void updateReplyTargetContent(String newContent) {
        if (replyToMessageId > 0 && !replyToRecalled) {
            replyToContent = newContent;
        }
    }

    public boolean isEdited() {
        return isEdited;
    }

    public void edit(String newContent) {
        content = newContent;
        isEdited = true;
    }

    public boolean isRead() {
        return isRead;
    }

    public void setRead(boolean read) {
        isRead = read;
    }

    @Override
    public String toString() {
        return "ChatMessage{" +
                "id=" + id +
                ", sender='" + sender + '\'' +
                ", content='" + content + '\'' +
                ", isMine=" + isMine +
                ", sentAt='" + sentAt + '\'' +
                '}';
    }
}
