#import <AppKit/AppKit.h>
#import <UserNotifications/UserNotifications.h>
#import <jni.h>

static JavaVM *vm;
static jobject callback;
static NSStatusItem *statusItem;
static NSMenuItem *primaryItem;
static NSMenuItem *finishItem;
static NSMenuItem *breakItem;

@interface QuietMenuDelegate : NSObject <UNUserNotificationCenterDelegate>
- (void)choose:(NSMenuItem *)item;
@end

@implementation QuietMenuDelegate
- (void)choose:(NSMenuItem *)item {
    JNIEnv *env;
    BOOL attach = (*vm)->GetEnv(vm, (void **)&env, JNI_VERSION_1_8) == JNI_EDETACHED;
    if (attach && (*vm)->AttachCurrentThreadAsDaemon(vm, (void **)&env, NULL) != JNI_OK) return;
    jclass type = (*env)->GetObjectClass(env, callback);
    jmethodID method = (*env)->GetMethodID(env, type, "invoke", "(I)V");
    if (method) (*env)->CallVoidMethod(env, callback, method, (jint)item.tag);
    if ((*env)->ExceptionCheck(env)) (*env)->ExceptionClear(env);
    (*env)->DeleteLocalRef(env, type);
    if (attach) (*vm)->DetachCurrentThread(vm);
}

- (void)userNotificationCenter:(UNUserNotificationCenter *)center
       willPresentNotification:(UNNotification *)notification
         withCompletionHandler:(void (^)(UNNotificationPresentationOptions))complete {
    UNNotificationPresentationOptions options = UNNotificationPresentationOptionBanner;
    if (notification.request.content.sound) options |= UNNotificationPresentationOptionSound;
    complete(options);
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
        statusItem.button.title = @"Quiet Interval";
        statusItem.button.toolTip = @"Quiet Interval focus timer";
        NSMenu *menu = [NSMenu new];
        menu.autoenablesItems = NO;
        menuItem(menu, @"Open Quiet Interval", 0);
        primaryItem = menuItem(menu, @"Start focus", 1);
        finishItem = menuItem(menu, @"Finish current block", 2);
        breakItem = menuItem(menu, @"Start break", 3);
        [menu addItem:NSMenuItem.separatorItem];
        menuItem(menu, @"Quit Quiet Interval", 4);
        statusItem.menu = menu;
    });
}

JNIEXPORT void JNICALL Java_org_quietinterval_desktop_MacStatus_update(
    JNIEnv *env, jobject self, jstring title, jstring primary, jboolean finish, jboolean rest, jboolean toggle
) {
    NSString *label = copyString(env, title);
    NSString *action = copyString(env, primary);
    dispatch_async(dispatch_get_main_queue(), ^{
        statusItem.button.title = label;
        primaryItem.title = action;
        primaryItem.enabled = toggle;
        finishItem.enabled = finish;
        breakItem.enabled = rest;
    });
}

JNIEXPORT void JNICALL Java_org_quietinterval_desktop_MacStatus_activate(JNIEnv *env, jobject self) {
    dispatch_async(dispatch_get_main_queue(), ^{
        [NSApp activateIgnoringOtherApps:YES];
    });
}

JNIEXPORT void JNICALL Java_org_quietinterval_desktop_MacStatus_alert(
    JNIEnv *env, jobject self, jstring title, jstring body, jboolean sound
) {
    NSString *heading = copyString(env, title);
    NSString *description = copyString(env, body);
    dispatch_async(dispatch_get_main_queue(), ^{
        if (!NSBundle.mainBundle.bundleIdentifier) {
            if (sound) NSBeep();
            return;
        }
        UNUserNotificationCenter *center = UNUserNotificationCenter.currentNotificationCenter;
        center.delegate = delegate;
        [center requestAuthorizationWithOptions:(UNAuthorizationOptionAlert | UNAuthorizationOptionSound)
                              completionHandler:^(BOOL granted, NSError *error) {
            if (!granted) return;
            UNMutableNotificationContent *content = [UNMutableNotificationContent new];
            content.title = heading;
            content.body = description;
            if (sound) content.sound = UNNotificationSound.defaultSound;
            UNNotificationRequest *request = [UNNotificationRequest requestWithIdentifier:NSUUID.UUID.UUIDString
                                                                                    content:content trigger:nil];
            [center addNotificationRequest:request withCompletionHandler:nil];
        }];
    });
}
