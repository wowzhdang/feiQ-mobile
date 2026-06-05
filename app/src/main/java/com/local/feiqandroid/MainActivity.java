package com.local.feiqandroid;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.local.feiqandroid.net.LanNode;
import com.local.feiqandroid.protocol.Peer;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.SocketException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class MainActivity extends Activity implements LanNode.Listener {
    private static final int REQUEST_PICK_FILE = 1001;
    private static final int TAB_MESSAGES = 0;
    private static final int TAB_DEVICES = 1;
    private static final int TAB_FILES = 2;
    private static final int TAB_LOGS = 3;

    private final List<Peer> peers = new ArrayList<>();
    private final Map<String, ArrayList<ChatItem>> conversations = new HashMap<>();
    private final ArrayList<FileRecord> fileRecords = new ArrayList<>();
    private final ArrayList<String> logs = new ArrayList<>();

    private LinearLayout root;
    private LinearLayout topBar;
    private FrameLayout content;
    private LinearLayout bottomTabs;
    private TextView titleView;
    private Button backButton;
    private Button topActionButton;
    private EditText messageInput;
    private ScrollView chatScrollView;

    private LanNode lanNode;
    private Peer activePeer;
    private int currentTab = TAB_MESSAGES;
    private String messageSearchQuery = "";
    private String deviceSearchQuery = "";
    private String fileSearchQuery = "";
    private String logSearchQuery = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildShell();
        installWindowInsets();
        lanNode = new LanNode(this, "Android手机", this);
        try {
            lanNode.start();
        } catch (SocketException e) {
            appendLog("启动失败：UDP 2425 无法监听：" + e.getMessage());
            Toast.makeText(this, "UDP 2425 启动失败", Toast.LENGTH_LONG).show();
        }
        showTab(TAB_MESSAGES);
    }

    @Override
    protected void onDestroy() {
        if (lanNode != null) {
            lanNode.stop();
        }
        super.onDestroy();
    }

    @Override
    public void onPeerListChanged(List<Peer> newPeers) {
        runOnUiThread(() -> {
            peers.clear();
            peers.addAll(newPeers);
            for (Peer peer : peers) {
                ensureConversation(peer);
            }
            if (activePeer != null) {
                activePeer = findPeer(activePeer.key(), activePeer);
            }
            refreshCurrentScreen();
        });
    }

    @Override
    public void onMessage(Peer peer, String message) {
        runOnUiThread(() -> {
            Peer realPeer = rememberPeer(peer);
            ensureConversation(realPeer).add(ChatItem.text(false, message, timeNow()));
            showChat(realPeer);
        });
    }

    @Override
    public void onFileOffered(Peer peer, String fileName, long size) {
        runOnUiThread(() -> {
            Peer realPeer = rememberPeer(peer);
            ensureConversation(realPeer).add(ChatItem.file(false, fileName, sizeText(size), "正在下载...", timeNow()));
            fileRecords.add(0, new FileRecord(fileName, realPeer.displayName(), sizeText(size), "接收中"));
            showChat(realPeer);
        });
    }

    @Override
    public void onFileSaved(Peer peer, String fileName, String path) {
        runOnUiThread(() -> {
            Peer realPeer = rememberPeer(peer);
            ensureConversation(realPeer).add(ChatItem.file(false, fileName, "已接收", "保存到：" + path, timeNow()));
            fileRecords.add(0, new FileRecord(fileName, realPeer.displayName(), "已接收", "已保存"));
            showChat(realPeer);
        });
    }

    @Override
    public void onFileFailed(Peer peer, String fileName, String error) {
        runOnUiThread(() -> {
            Peer realPeer = rememberPeer(peer);
            ensureConversation(realPeer).add(ChatItem.file(false, fileName, "下载失败", error, timeNow()));
            fileRecords.add(0, new FileRecord(fileName, realPeer.displayName(), "失败", error));
            showChat(realPeer);
        });
    }

    @Override
    public void onFileSendFailed(Peer peer, String fileName, String error) {
        runOnUiThread(() -> {
            Peer realPeer = rememberPeer(peer);
            ensureConversation(realPeer).add(ChatItem.file(true, fileName, "发送失败", error, timeNow()));
            fileRecords.add(0, new FileRecord(fileName, realPeer.displayName(), "发送失败", error));
            showChat(realPeer);
        });
    }

    @Override
    public void onLog(String line) {
        runOnUiThread(() -> appendLog(line));
    }

    private void buildShell() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(237, 237, 237));

        topBar = new LinearLayout(this);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(6), dp(4), dp(6), dp(4));
        topBar.setBackgroundColor(Color.rgb(247, 247, 247));
        root.addView(topBar, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(52)));

        backButton = new Button(this);
        backButton.setText("‹");
        backButton.setTextSize(24);
        backButton.setOnClickListener(v -> showTab(currentTab));
        topBar.addView(backButton, new LinearLayout.LayoutParams(dp(48), LinearLayout.LayoutParams.MATCH_PARENT));

        titleView = new TextView(this);
        titleView.setGravity(Gravity.CENTER);
        titleView.setTextSize(18);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        topBar.addView(titleView, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));

        topActionButton = new Button(this);
        topActionButton.setText("刷新");
        topActionButton.setTextSize(13);
        topActionButton.setOnClickListener(v -> {
            if (lanNode != null) {
                lanNode.broadcastEntry();
                Toast.makeText(this, "已刷新局域网设备", Toast.LENGTH_SHORT).show();
            }
        });
        topBar.addView(topActionButton, new LinearLayout.LayoutParams(dp(64), LinearLayout.LayoutParams.MATCH_PARENT));

        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        bottomTabs = new LinearLayout(this);
        bottomTabs.setOrientation(LinearLayout.HORIZONTAL);
        bottomTabs.setBackgroundColor(Color.rgb(247, 247, 247));
        root.addView(bottomTabs, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(58)));
        bottomTabs.addView(tabButton("消息", TAB_MESSAGES), tabParams());
        bottomTabs.addView(tabButton("设备", TAB_DEVICES), tabParams());
        bottomTabs.addView(tabButton("文件", TAB_FILES), tabParams());
        bottomTabs.addView(tabButton("日志", TAB_LOGS), tabParams());

        setContentView(root);
    }

    private void installWindowInsets() {
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        getWindow().setStatusBarColor(Color.rgb(247, 247, 247));
        getWindow().setNavigationBarColor(Color.rgb(247, 247, 247));
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
        }
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            int left;
            int top;
            int right;
            int bottom;
            if (Build.VERSION.SDK_INT >= 30) {
                Insets systemBars = insets.getInsets(WindowInsets.Type.systemBars());
                Insets ime = insets.getInsets(WindowInsets.Type.ime());
                left = systemBars.left;
                top = systemBars.top;
                right = systemBars.right;
                bottom = Math.max(systemBars.bottom, ime.bottom);
            } else {
                left = insets.getSystemWindowInsetLeft();
                top = insets.getSystemWindowInsetTop();
                right = insets.getSystemWindowInsetRight();
                bottom = insets.getSystemWindowInsetBottom();
            }
            view.setPadding(left, top, right, bottom);
            return insets;
        });
        root.requestApplyInsets();
    }

    private LinearLayout.LayoutParams tabParams() {
        return new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
    }

    private Button tabButton(String label, int tab) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextSize(13);
        button.setAllCaps(false);
        button.setOnClickListener(v -> showTab(tab));
        return button;
    }

    private void showTab(int tab) {
        currentTab = tab;
        activePeer = null;
        backButton.setVisibility(View.INVISIBLE);
        topActionButton.setVisibility(tab == TAB_MESSAGES || tab == TAB_DEVICES ? View.VISIBLE : View.INVISIBLE);
        bottomTabs.setVisibility(View.VISIBLE);
        content.removeAllViews();
        if (tab == TAB_MESSAGES) {
            titleView.setText("飞Q");
            renderMessagesTab();
        } else if (tab == TAB_DEVICES) {
            titleView.setText("设备");
            renderDevicesTab();
        } else if (tab == TAB_FILES) {
            titleView.setText("文件");
            renderFilesTab();
        } else {
            titleView.setText("日志");
            renderLogsTab();
        }
        updateTabStyles();
    }

    private void showChat(Peer peer) {
        activePeer = peer;
        backButton.setVisibility(View.VISIBLE);
        topActionButton.setVisibility(View.INVISIBLE);
        bottomTabs.setVisibility(View.GONE);
        titleView.setText(peer.displayName());
        content.removeAllViews();

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(Color.rgb(237, 237, 237));
        content.addView(page, fill());

        chatScrollView = new ScrollView(this);
        LinearLayout messages = new LinearLayout(this);
        messages.setOrientation(LinearLayout.VERTICAL);
        messages.setPadding(dp(10), dp(12), dp(10), dp(12));
        chatScrollView.addView(messages);
        page.addView(chatScrollView, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        ArrayList<ChatItem> items = ensureConversation(peer);
        if (items.isEmpty()) {
            TextView empty = mutedText("还没有消息。可以直接发送文字或文件。");
            empty.setGravity(Gravity.CENTER);
            messages.addView(empty, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(160)));
        } else {
            TextView tip = centerTip("今天");
            messages.addView(tip);
            for (ChatItem item : items) {
                messages.addView(chatRow(item));
            }
        }

        LinearLayout composer = new LinearLayout(this);
        composer.setGravity(Gravity.BOTTOM);
        composer.setPadding(dp(8), dp(7), dp(8), dp(9));
        composer.setBackgroundColor(Color.rgb(247, 247, 247));
        page.addView(composer, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(58)));

        Button fileButton = new Button(this);
        fileButton.setText("＋");
        fileButton.setTextSize(22);
        fileButton.setOnClickListener(v -> pickFile());
        composer.addView(fileButton, new LinearLayout.LayoutParams(dp(42), LinearLayout.LayoutParams.MATCH_PARENT));

        messageInput = new EditText(this);
        messageInput.setHint("发消息");
        messageInput.setSingleLine(false);
        messageInput.setMinLines(1);
        messageInput.setMaxLines(3);
        messageInput.setBackgroundColor(Color.WHITE);
        composer.addView(messageInput, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));

        Button sendButton = new Button(this);
        sendButton.setText("发送");
        sendButton.setTextSize(13);
        sendButton.setTextColor(Color.WHITE);
        sendButton.setBackgroundColor(Color.rgb(7, 193, 96));
        sendButton.setOnClickListener(this::sendMessage);
        composer.addView(sendButton, new LinearLayout.LayoutParams(dp(58), LinearLayout.LayoutParams.MATCH_PARENT));

        chatScrollView.post(() -> chatScrollView.fullScroll(View.FOCUS_DOWN));
    }

    private View chatRow(ChatItem item) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(item.mine ? Gravity.RIGHT : Gravity.LEFT);
        row.setPadding(0, dp(4), 0, dp(8));

        TextView bubble = new TextView(this);
        bubble.setText(item.displayText());
        bubble.setTextSize(15);
        bubble.setTextColor(Color.rgb(30, 30, 30));
        bubble.setLineSpacing(0, 1.08f);
        bubble.setPadding(dp(10), dp(8), dp(10), dp(8));
        bubble.setBackground(bubbleBg(item.mine ? Color.rgb(149, 236, 105) : Color.WHITE));
        row.addView(bubble, new LinearLayout.LayoutParams((int) (getResources().getDisplayMetrics().widthPixels * 0.72f), LinearLayout.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private void renderMessagesTab() {
        LinearLayout page = verticalList();
        LinearLayout results = verticalList();
        page.addView(searchBox("搜索设备 / 文件 / 消息", messageSearchQuery, text -> {
            messageSearchQuery = text;
            renderMessagesResults(results);
        }));
        page.addView(results);
        renderMessagesResults(results);
        content.addView(wrapScroll(page), fill());
    }

    private void renderDevicesTab() {
        LinearLayout page = verticalList();
        LinearLayout results = verticalList();
        page.addView(searchBox("搜索局域网设备", deviceSearchQuery, text -> {
            deviceSearchQuery = text;
            renderDevicesResults(results);
        }));
        page.addView(results);
        renderDevicesResults(results);
        content.addView(wrapScroll(page), fill());
    }

    private void renderFilesTab() {
        LinearLayout page = verticalList();
        LinearLayout results = verticalList();
        page.addView(searchBox("搜索文件 / 设备 / 状态", fileSearchQuery, text -> {
            fileSearchQuery = text;
            renderFilesResults(results);
        }));
        page.addView(results);
        renderFilesResults(results);
        content.addView(wrapScroll(page), fill());
    }

    private void renderLogsTab() {
        LinearLayout page = verticalList();
        LinearLayout results = verticalList();
        page.addView(searchBox("搜索日志", logSearchQuery, text -> {
            logSearchQuery = text;
            renderLogsResults(results);
        }));
        page.addView(results);
        renderLogsResults(results);
        content.addView(wrapScroll(page), fill());
    }

    private void renderMessagesResults(LinearLayout list) {
        list.removeAllViews();
        String query = normalized(messageSearchQuery);
        int count = 0;
        for (Peer peer : peers) {
            if (query.isEmpty() || matchesPeer(peer, query) || matchesConversation(peer, query)) {
                list.addView(conversationRow(peer));
                count++;
            }
        }
        if (!query.isEmpty()) {
            int fileCount = 0;
            for (FileRecord record : fileRecords) {
                if (matchesFileRecord(record, query)) {
                    if (fileCount == 0) {
                        list.addView(sectionTitle("文件记录"));
                    }
                    list.addView(fileRow(record));
                    fileCount++;
                }
            }
            count += fileCount;
        }
        if (count == 0) {
            list.addView(emptyBlock(query.isEmpty() ? "等待发现局域网设备..." : "没有搜到相关设备、消息或文件。"));
        }
    }

    private void renderDevicesResults(LinearLayout list) {
        list.removeAllViews();
        String query = normalized(deviceSearchQuery);
        int count = 0;
        for (Peer peer : peers) {
            if (query.isEmpty() || matchesPeer(peer, query)) {
                list.addView(deviceRow(peer, "在线"));
                count++;
            }
        }
        Peer self = new Peer("192.168.1.184", 2425, "Android手机", "本机");
        if (query.isEmpty() || matchesPeer(self, query) || containsText("本机", query)) {
            list.addView(deviceRow(self, "本机"));
            count++;
        }
        if (count == 0) {
            list.addView(emptyBlock("没有搜到这个设备。"));
        }
    }

    private void renderFilesResults(LinearLayout list) {
        list.removeAllViews();
        String query = normalized(fileSearchQuery);
        int count = 0;
        for (FileRecord record : fileRecords) {
            if (query.isEmpty() || matchesFileRecord(record, query)) {
                list.addView(fileRow(record));
                count++;
            }
        }
        if (count == 0) {
            list.addView(emptyBlock(query.isEmpty() ? "还没有文件记录。收到或发送文件后会出现在这里。" : "没有搜到相关文件。"));
        }
    }

    private void renderLogsResults(LinearLayout list) {
        list.removeAllViews();
        TextView view = new TextView(this);
        view.setTextSize(12);
        view.setTextColor(Color.rgb(230, 230, 230));
        view.setPadding(dp(12), dp(12), dp(12), dp(20));
        view.setBackgroundColor(Color.rgb(24, 26, 30));
        StringBuilder builder = new StringBuilder();
        String query = normalized(logSearchQuery);
        for (String log : logs) {
            if (query.isEmpty() || containsText(log, query)) {
                builder.append(log).append('\n');
            }
        }
        view.setText(builder.length() == 0 ? (query.isEmpty() ? "暂无日志" : "没有搜到相关日志") : builder.toString());
        list.addView(view, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    private View conversationRow(Peer peer) {
        ChatItem last = lastItem(peer);
        String subtitle = last == null ? "点击开始聊天" : last.shortText();
        LinearLayout row = baseRow();
        row.addView(avatar(peer), new LinearLayout.LayoutParams(dp(48), dp(48)));
        row.addView(rowText(peer.displayName(), subtitle), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.setOnClickListener(v -> showChat(peer));
        return row;
    }

    private View deviceRow(Peer peer, String state) {
        LinearLayout row = baseRow();
        row.addView(avatar(peer), new LinearLayout.LayoutParams(dp(44), dp(44)));
        row.addView(rowText(peer.displayName(), peer.address + " · UDP/TCP 2425 · " + state), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        if (!"本机".equals(state)) {
            row.setOnClickListener(v -> showChat(peer));
        }
        return row;
    }

    private View fileRow(FileRecord record) {
        LinearLayout row = baseRow();
        TextView icon = squareIcon("FILE", Color.rgb(229, 240, 255), Color.rgb(52, 120, 212));
        row.addView(icon, new LinearLayout.LayoutParams(dp(48), dp(48)));
        row.addView(rowText(record.name, record.peer + " · " + record.size + " · " + record.status), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private LinearLayout baseRow() {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        row.setBackgroundColor(Color.WHITE);
        return row;
    }

    private TextView avatar(Peer peer) {
        String text = peer.userName.isEmpty() ? "?" : peer.userName.substring(0, 1).toUpperCase(Locale.ROOT);
        return squareIcon(text, Color.rgb(31, 177, 90), Color.WHITE);
    }

    private TextView squareIcon(String text, int bg, int fg) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(text.length() > 2 ? 11 : 18);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setGravity(Gravity.CENTER);
        view.setTextColor(fg);
        view.setBackground(bubbleBg(bg));
        return view;
    }

    private LinearLayout rowText(String title, String subtitle) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(10), 0, 0, 0);
        TextView titleView = new TextView(this);
        titleView.setText(title);
        titleView.setTextSize(16);
        titleView.setTextColor(Color.rgb(25, 25, 25));
        TextView sub = mutedText(subtitle);
        sub.setSingleLine(true);
        box.addView(titleView);
        box.addView(sub);
        return box;
    }

    private EditText searchBox(String hint, String value, SearchCallback callback) {
        EditText view = new EditText(this);
        view.setHint(hint);
        view.setText(value == null ? "" : value);
        view.setTextSize(14);
        view.setTextColor(Color.rgb(40, 40, 40));
        view.setHintTextColor(Color.rgb(130, 130, 130));
        view.setGravity(Gravity.CENTER);
        view.setSingleLine(true);
        view.setInputType(InputType.TYPE_CLASS_TEXT);
        view.setPadding(dp(12), 0, dp(12), 0);
        view.setBackground(bubbleBg(Color.WHITE));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(44));
        params.setMargins(dp(10), dp(10), dp(10), dp(8));
        view.setLayoutParams(params);
        view.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                callback.onSearch(s == null ? "" : s.toString());
            }
        });
        view.setSelection(view.getText().length());
        return view;
    }

    private TextView sectionTitle(String text) {
        TextView view = mutedText(text);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setPadding(dp(12), dp(14), dp(12), dp(6));
        return view;
    }

    private boolean matchesPeer(Peer peer, String query) {
        return containsText(peer.displayName(), query)
                || containsText(peer.userName, query)
                || containsText(peer.hostName, query)
                || containsText(peer.address, query);
    }

    private boolean matchesConversation(Peer peer, String query) {
        ArrayList<ChatItem> items = ensureConversation(peer);
        for (ChatItem item : items) {
            if (containsText(item.displayText(), query) || containsText(item.shortText(), query)) {
                return true;
            }
        }
        return false;
    }

    private boolean matchesFileRecord(FileRecord record, String query) {
        return containsText(record.name, query)
                || containsText(record.peer, query)
                || containsText(record.size, query)
                || containsText(record.status, query);
    }

    private boolean containsText(String value, String query) {
        return normalized(value).contains(query);
    }

    private String normalized(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private TextView emptyBlock(String text) {
        TextView view = mutedText(text);
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(20), dp(60), dp(20), dp(60));
        return view;
    }

    private TextView mutedText(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(13);
        view.setTextColor(Color.rgb(120, 120, 120));
        return view;
    }

    private TextView centerTip(String text) {
        TextView view = mutedText(text);
        view.setGravity(Gravity.CENTER);
        view.setPadding(0, dp(4), 0, dp(8));
        return view;
    }

    private ScrollView wrapScroll(View child) {
        ScrollView scroll = new ScrollView(this);
        scroll.addView(child);
        return scroll;
    }

    private LinearLayout verticalList() {
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setBackgroundColor(Color.rgb(237, 237, 237));
        return list;
    }

    private FrameLayout.LayoutParams fill() {
        return new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
    }

    private GradientDrawable bubbleBg(int color) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(6));
        return drawable;
    }

    private void updateTabStyles() {
        for (int i = 0; i < bottomTabs.getChildCount(); i++) {
            Button button = (Button) bottomTabs.getChildAt(i);
            button.setTextColor(i == currentTab ? Color.rgb(7, 193, 96) : Color.rgb(90, 90, 90));
            button.setTypeface(i == currentTab ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
    }

    private void refreshCurrentScreen() {
        if (activePeer != null) {
            showChat(activePeer);
        } else {
            showTab(currentTab);
        }
    }

    private void sendMessage(View view) {
        if (activePeer == null) {
            Toast.makeText(this, "先选择一个设备", Toast.LENGTH_SHORT).show();
            return;
        }
        String message = messageInput.getText().toString().trim();
        if (message.isEmpty()) {
            Toast.makeText(this, "先输入文字", Toast.LENGTH_SHORT).show();
            return;
        }
        lanNode.sendMessage(activePeer, message);
        ensureConversation(activePeer).add(ChatItem.text(true, message, timeNow()));
        messageInput.setText("");
        showChat(activePeer);
    }

    private void pickFile() {
        if (activePeer == null) {
            Toast.makeText(this, "先选择一个设备", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent, REQUEST_PICK_FILE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_PICK_FILE || resultCode != RESULT_OK || data == null || data.getData() == null || activePeer == null) {
            return;
        }
        try {
            Uri uri = data.getData();
            String displayName = displayName(uri);
            File cached = copyToOutgoingCache(uri, displayName);
            lanNode.sendFile(activePeer, cached, displayName, "文件：" + displayName);
            ensureConversation(activePeer).add(ChatItem.file(true, displayName, sizeText(cached.length()), "等待对方接收", timeNow()));
            fileRecords.add(0, new FileRecord(displayName, activePeer.displayName(), sizeText(cached.length()), "已发送通知"));
            showChat(activePeer);
        } catch (Exception e) {
            appendLog("选择/发送文件失败：" + e.getMessage());
            Toast.makeText(this, "发送文件失败", Toast.LENGTH_SHORT).show();
        }
    }

    private Peer rememberPeer(Peer peer) {
        for (Peer existing : peers) {
            if (existing.key().equals(peer.key())) {
                return existing;
            }
        }
        peers.add(peer);
        return peer;
    }

    private Peer findPeer(String key, Peer fallback) {
        for (Peer peer : peers) {
            if (peer.key().equals(key)) {
                return peer;
            }
        }
        return fallback;
    }

    private ArrayList<ChatItem> ensureConversation(Peer peer) {
        ArrayList<ChatItem> conversation = conversations.get(peer.key());
        if (conversation == null) {
            conversation = new ArrayList<>();
            conversations.put(peer.key(), conversation);
        }
        return conversation;
    }

    private ChatItem lastItem(Peer peer) {
        ArrayList<ChatItem> items = ensureConversation(peer);
        return items.isEmpty() ? null : items.get(items.size() - 1);
    }

    private File copyToOutgoingCache(Uri uri, String displayName) throws Exception {
        File dir = new File(getCacheDir(), "outgoing");
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IllegalStateException("无法创建缓存目录：" + dir);
        }
        File target = uniqueFile(dir, safeName(displayName));
        try (InputStream input = getContentResolver().openInputStream(uri);
             FileOutputStream output = new FileOutputStream(target)) {
            if (input == null) {
                throw new IllegalStateException("无法读取文件");
            }
            byte[] buffer = new byte[64 * 1024];
            int read;
            while ((read = input.read(buffer)) >= 0) {
                output.write(buffer, 0, read);
            }
        }
        return target;
    }

    private String displayName(Uri uri) {
        try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (index >= 0) {
                    String value = cursor.getString(index);
                    if (value != null && !value.trim().isEmpty()) {
                        return value;
                    }
                }
            }
        } catch (Exception ignored) {
        }
        String fallback = uri.getLastPathSegment();
        return fallback == null || fallback.trim().isEmpty() ? "file.bin" : fallback;
    }

    private File uniqueFile(File folder, String name) {
        File candidate = new File(folder, name);
        if (!candidate.exists()) {
            return candidate;
        }
        int dot = name.lastIndexOf('.');
        String stem = dot > 0 ? name.substring(0, dot) : name;
        String suffix = dot > 0 ? name.substring(dot) : "";
        for (int i = 1; i < 10000; i++) {
            candidate = new File(folder, stem + " (" + i + ")" + suffix);
            if (!candidate.exists()) {
                return candidate;
            }
        }
        return new File(folder, System.currentTimeMillis() + "-" + name);
    }

    private String safeName(String value) {
        String name = value == null ? "file.bin" : value.replace('\\', '/');
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        name = name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_").trim();
        return name.isEmpty() ? "file.bin" : name;
    }

    private void appendLog(String line) {
        logs.add("[" + timeNow() + "] " + line);
        if (logs.size() > 300) {
            logs.remove(0);
        }
        if (activePeer == null && currentTab == TAB_LOGS) {
            showTab(TAB_LOGS);
        }
    }

    private String timeNow() {
        return new SimpleDateFormat("HH:mm:ss", Locale.CHINA).format(new Date());
    }

    private String sizeText(long bytes) {
        if (bytes >= 1024 * 1024) {
            return String.format(Locale.CHINA, "%.1f MB", bytes / 1024f / 1024f);
        }
        if (bytes >= 1024) {
            return String.format(Locale.CHINA, "%.0f KB", bytes / 1024f);
        }
        return bytes + " bytes";
    }

    private int dp(int value) {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(value * density);
    }

    private interface SearchCallback {
        void onSearch(String text);
    }

    private static final class ChatItem {
        final boolean mine;
        final boolean file;
        final String text;
        final String fileName;
        final String meta;
        final String status;
        final String time;

        static ChatItem text(boolean mine, String text, String time) {
            return new ChatItem(mine, false, text, "", "", "", time);
        }

        static ChatItem file(boolean mine, String fileName, String meta, String status, String time) {
            return new ChatItem(mine, true, "", fileName, meta, status, time);
        }

        ChatItem(boolean mine, boolean file, String text, String fileName, String meta, String status, String time) {
            this.mine = mine;
            this.file = file;
            this.text = text;
            this.fileName = fileName;
            this.meta = meta;
            this.status = status;
            this.time = time;
        }

        String displayText() {
            if (file) {
                return fileName + "\n" + meta + "\n" + status;
            }
            return text;
        }

        String shortText() {
            return file ? "[文件] " + fileName + " · " + status : text;
        }
    }

    private static final class FileRecord {
        final String name;
        final String peer;
        final String size;
        final String status;

        FileRecord(String name, String peer, String size, String status) {
            this.name = name;
            this.peer = peer;
            this.size = size;
            this.status = status;
        }
    }
}
