# Reconcile notes

The exported project mixed two incompatible generations of the code and had export damage. What changed:

## Export damage repaired
- `/**` comment openers had been reduced to `/` (8 files); closing `*/` were orphaned.
- Underscores became `*` (`catch (*: Exception)`, `(*, cfg)`, `__` separators), `$` was dropped in several string templates.
- `ShizukuBridge.typeText` escapes and `removePrefix("```json")` fences were stripped.

## Rewritten to match the newer router/service API
- `automation/*` (DumpNode, StepOutcome, NodeTreeDumper object, ActionDispatcher(service), GestureHelper(service), SelectorResolver, NumberedOverlay, WaitConditions, PopupDismisser, SelfHealer)
- `macro/*` (Macro, SlotFiller, ConfigPatch, CompileResult, SaveResult, PatchSummary, PatchValidator, MacroRecorder, MacroReplayer, ConfigCompiler)
- `device/*` (AppLauncher, ContactsResolver + Contact/ContactResult, AliasManager, CallController, MediaController, SystemActions)
- `stt/*` (SttListener, SttEngine, ModelLocator, toFloats, VocabularyInjector, SystemSpeechFallback) and placeholder `VoskEngine` / `SherpaOnnxEngine` / `SileroVad`
- `chat/ChatConsoleViewModel` (AndroidViewModel, uses ExecutionRouter), `ChatConsoleActivity`, `ChatScreen`, `OverlayChatDrawer`, `MacroPatchPreviewCard`

## Other fixes
- Gradle: kotlinx.serialization plugin + json dependency, lifecycle-service, lifecycle-runtime-compose, ML Kit Devanagari.
- `AiPool.COMPILER` key now matches `agent_and_config_compiler` in ai_providers.json.
- `wait_for` accepts the string shorthand (`"window_update"`) used in some app configs; before, those configs would have failed to decode.
- `VoiceAssistantService.listening` is now a MutableStateFlow (it was assigned while typed read-only).
- Unit tests updated to the current APIs.

## Known gaps
- Vosk and sherpa-onnx are placeholders (`load()` returns false), so speech uses the Android SpeechRecognizer fallback until real engines are added.
- Nothing here has been compiled: the authoring environment had no Android toolchain. Expect a CI round or two for leftover errors.
