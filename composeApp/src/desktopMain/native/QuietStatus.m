#import <AppKit/AppKit.h>
#import <Carbon/Carbon.h>
#import <UserNotifications/UserNotifications.h>
#import <jni.h>

static JavaVM *vm;
static jobject callback;
static NSStatusItem *statusItem;
enum {
    OpenTimer, StartFocus, StartShortBreak, StartLongBreak, PauseResume, Finish, CancelCycle, SubtractTime, AddTime,
    SwitchPhase, ShortcutCount, Quit = 20, ShortcutStatus = 0x1000,
};
static NSMenuItem *menuItems[ShortcutCount];
static EventHotKeyRef shortcutRefs[ShortcutCount];
static EventHandlerRef shortcutHandler;
static const OSType shortcutSignature = 'QIhk';

static void sendAction(jint action) {
    if (!vm || !callback) return;
    JNIEnv *env = NULL;
    jint result = (*vm)->GetEnv(vm, (void **)&env, JNI_VERSION_1_8);
    BOOL attach = result == JNI_EDETACHED;
    if (attach && (*vm)->AttachCurrentThreadAsDaemon(vm, (void **)&env, NULL) != JNI_OK) return;
    if (!env) return;
    jclass type = (*env)->GetObjectClass(env, callback);
    jmethodID method = (*env)->GetMethodID(env, type, "invoke", "(I)V");
    if (method) (*env)->CallVoidMethod(env, callback, method, action);
    if ((*env)->ExceptionCheck(env)) (*env)->ExceptionClear(env);
    (*env)->DeleteLocalRef(env, type);
    if (attach) (*vm)->DetachCurrentThread(vm);
}

static OSStatus shortcutReleased(EventHandlerCallRef next, EventRef event, void *context) {
    EventHotKeyID shortcut;
    if (GetEventParameter(event, kEventParamDirectObject, typeEventHotKeyID, NULL,
                          sizeof(shortcut), NULL, &shortcut) != noErr ||
        shortcut.signature != shortcutSignature || shortcut.id == 0 || shortcut.id > ShortcutCount) {
        return eventNotHandledErr;
    }
    sendAction((jint)shortcut.id - 1);
    return noErr;
}

static int registerShortcuts(BOOL enabled) {
    for (int i = 0; i < ShortcutCount; i++) {
        if (shortcutRefs[i]) UnregisterEventHotKey(shortcutRefs[i]);
        shortcutRefs[i] = NULL;
    }
    if (!enabled) return 0;

    if (!shortcutHandler) {
        const EventTypeSpec released = {kEventClassKeyboard, kEventHotKeyReleased};
        const OSStatus result = InstallApplicationEventHandler(shortcutReleased, 1, &released, NULL, &shortcutHandler);
        if (result != noErr) return 0;
    }
    const UInt32 keys[ShortcutCount] = {
        kVK_ANSI_T, kVK_ANSI_S, kVK_ANSI_B, kVK_ANSI_L, kVK_ANSI_P,
        kVK_ANSI_F, kVK_ANSI_X, kVK_ANSI_Minus, kVK_ANSI_Equal, kVK_ANSI_N,
    };
    int registered = 0;
    for (int i = 0; i < ShortcutCount; i++) {
        const EventHotKeyID shortcut = {shortcutSignature, (UInt32)i + 1};
        const OSStatus result = RegisterEventHotKey(
            keys[i], controlKey | shiftKey, shortcut, GetApplicationEventTarget(), 0, &shortcutRefs[i]
        );
        if (result == noErr) registered |= 1 << i;
    }
    return registered;
}

@interface QuietMenuDelegate : NSObject <UNUserNotificationCenterDelegate>
- (void)choose:(NSMenuItem *)item;
@end

@implementation QuietMenuDelegate
- (void)choose:(NSMenuItem *)item {
    sendAction((jint)item.tag);
}

- (void)userNotificationCenter:(UNUserNotificationCenter *)center
       willPresentNotification:(UNNotification *)notification
         withCompletionHandler:(void (^)(UNNotificationPresentationOptions))complete {
    complete(UNNotificationPresentationOptionBanner | UNNotificationPresentationOptionList);
}
@end

static QuietMenuDelegate *delegate;

static NSMenuItem *menuItem(NSMenu *menu, NSString *name, NSInteger action) {
    NSMenuItem *item = [menu addItemWithTitle:name action:@selector(choose:) keyEquivalent:@""];
    item.target = delegate;
    item.tag = action;
    return item;
}

static NSString *copyString(JNIEnv *env, jstring value) {
    const jchar *chars = (*env)->GetStringChars(env, value, NULL);
    if (!chars) return @"";
    NSString *result = [NSString stringWithCharacters:chars length:(NSUInteger)(*env)->GetStringLength(env, value)];
    (*env)->ReleaseStringChars(env, value, chars);
    return result;
}

JNIEXPORT void JNICALL Java_org_quietinterval_desktop_MacStatus_install(JNIEnv *env, jobject self, jobject action) {
    (*env)->GetJavaVM(env, &vm);
    callback = (*env)->NewGlobalRef(env, action);
    dispatch_async(dispatch_get_main_queue(), ^{
        delegate = [QuietMenuDelegate new];
        statusItem = [NSStatusBar.systemStatusBar statusItemWithLength:NSVariableStatusItemLength];
        NSImage *icon = [NSImage imageWithSystemSymbolName:@"timer" accessibilityDescription:@"Day Dial"];
        icon.template = YES;
        statusItem.button.image = icon;
        statusItem.button.imagePosition = NSImageLeft;
        statusItem.button.font = [NSFont monospacedDigitSystemFontOfSize:NSFont.systemFontSize weight:NSFontWeightRegular];
        statusItem.button.toolTip = @"Day Dial focus timer";
        NSMenu *menu = [NSMenu new];
        menu.autoenablesItems = NO;
        menuItems[OpenTimer] = menuItem(menu, @"Open Day Dial", OpenTimer);
        menuItems[StartFocus] = menuItem(menu, @"Start focus", StartFocus);
        menuItems[StartShortBreak] = menuItem(menu, @"Start short break", StartShortBreak);
        menuItems[StartLongBreak] = menuItem(menu, @"Start long break", StartLongBreak);
        [menu addItem:NSMenuItem.separatorItem];
        menuItems[SubtractTime] = menuItem(menu, @"Subtract 5 minutes", SubtractTime);
        menuItems[AddTime] = menuItem(menu, @"Add 5 minutes", AddTime);
        menuItems[PauseResume] = menuItem(menu, @"Pause", PauseResume);
        menuItems[SwitchPhase] = menuItem(menu, @"Switch phase", SwitchPhase);
        menuItems[Finish] = menuItem(menu, @"Finish & save", Finish);
        menuItems[CancelCycle] = menuItem(menu, @"Discard", CancelCycle);
        [menu addItem:NSMenuItem.separatorItem];
        menuItem(menu, @"Quit Day Dial", Quit);
        statusItem.menu = menu;
    });
}

JNIEXPORT void JNICALL Java_org_quietinterval_desktop_MacStatus_update(
    JNIEnv *env, jobject self, jstring title, jstring summary, jstring pause, jstring switchPhase, jboolean running, jboolean canStart
) {
    NSString *label = copyString(env, title);
    NSString *description = [@"Day Dial · " stringByAppendingString:copyString(env, summary)];
    NSString *pauseTitle = copyString(env, pause);
    NSString *switchTitle = copyString(env, switchPhase);
    dispatch_async(dispatch_get_main_queue(), ^{
        statusItem.button.title = label;
        statusItem.button.toolTip = description;
        [statusItem.button setAccessibilityLabel:description];
        menuItems[PauseResume].title = pauseTitle;
        menuItems[SwitchPhase].title = switchTitle;
        for (int i = StartFocus; i <= StartLongBreak; i++) menuItems[i].enabled = canStart;
        for (int i = PauseResume; i < ShortcutCount; i++) menuItems[i].enabled = running;
    });
}

JNIEXPORT void JNICALL Java_org_quietinterval_desktop_MacStatus_configureShortcuts(
    JNIEnv *env, jobject self, jboolean enabled
) {
    dispatch_async(dispatch_get_main_queue(), ^{
        sendAction(ShortcutStatus + registerShortcuts(enabled));
    });
}

JNIEXPORT void JNICALL Java_org_quietinterval_desktop_MacStatus_activate(JNIEnv *env, jobject self) {
    dispatch_async(dispatch_get_main_queue(), ^{
        if (@available(macOS 14.0, *)) [NSApp activate];
        else [NSApp activateIgnoringOtherApps:YES];
    });
}

JNIEXPORT jboolean JNICALL Java_org_quietinterval_desktop_MacStatus_reduceMotion(JNIEnv *env, jobject self) {
    return NSWorkspace.sharedWorkspace.accessibilityDisplayShouldReduceMotion ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL Java_org_quietinterval_desktop_MacStatus_prepareAlerts(JNIEnv *env, jobject self) {
    dispatch_async(dispatch_get_main_queue(), ^{
        if (!NSBundle.mainBundle.bundleIdentifier) return;
        static dispatch_once_t once;
        dispatch_once(&once, ^{
            [UNUserNotificationCenter.currentNotificationCenter requestAuthorizationWithOptions:UNAuthorizationOptionAlert
                                                                             completionHandler:^(BOOL granted, NSError *error) {}];
        });
    });
}

JNIEXPORT void JNICALL Java_org_quietinterval_desktop_MacStatus_alert(
    JNIEnv *env, jobject self, jstring title, jstring body, jboolean sound
) {
    NSString *heading = copyString(env, title);
    NSString *description = copyString(env, body);
    dispatch_async(dispatch_get_main_queue(), ^{
        // The app's chime is independent of Notification Center authorization.
        if (sound && ![[NSSound soundNamed:@"Glass"] play]) NSBeep();
        if (!NSBundle.mainBundle.bundleIdentifier) return;
        UNUserNotificationCenter *center = UNUserNotificationCenter.currentNotificationCenter;
        center.delegate = delegate;
        [center requestAuthorizationWithOptions:UNAuthorizationOptionAlert
                              completionHandler:^(BOOL granted, NSError *error) {
            if (!granted) return;
            UNMutableNotificationContent *content = [UNMutableNotificationContent new];
            content.title = heading;
            content.body = description;
            UNNotificationRequest *request = [UNNotificationRequest requestWithIdentifier:NSUUID.UUID.UUIDString
                                                                                    content:content trigger:nil];
            [center addNotificationRequest:request withCompletionHandler:nil];
        }];
    });
}
