# License compliance

StudioGram is based on Telegram Android. The project keeps its GNU GPL v2.0 license, copyright notices and upstream attribution. The Android fork and modifications are available in the public repository. Preserve third-party license notices and source references.

For every binary release, tie the signed APK to a source tag. The source archive contains tracked files. Use the Git tag, `.gitmodules` and recorded gitlinks to retrieve the matching upstream source for submodules. Verify that every prebuilt artifact in the APK has a documented origin and that its corresponding source and build scripts are accessible where required. Complete the distribution-specific license inventory before declaring 1.0 ready.

The Lab bundles the Manrope variable typeface unmodified under the SIL Open Font License 1.1. The license is packaged alongside the font. [Pinned font source](https://github.com/google/fonts/tree/b31870aff700ab7a1d74fa0c6887d95beb9e0037/ofl/manrope).

StudioGram registers its own Android application ID and uses its own Telegram API application credentials. The StudioGram title, launcher mark and description identify the fork. Review the in-app intro, basic Telegram functions, sponsored-message support and use of platform data before stable distribution.

Evaluate any future commercial service against the actual code and integration boundary. Physical separation alone does not settle license questions. The 1.0 client has no commercial server requirement.

[StudioGram GPL license](../LICENSE) · [Upstream source and notices](https://github.com/TelegramMessenger/Telegram-Android) · [Telegram API Terms](https://core.telegram.org/api/terms)
