package com.example.voiceassistant.stt

/** Callbacks from a streaming engine. Invoked on engine threads. */
interface SttListener {
    fun onPartial(text: String)

    /** [confidence] is 0..1, or a negative number when the engine cannot tell. */
    fun onFinal(text: String, confidence: Float)

    fun onError(t: Throwable)
}

/** Streaming speech-to-text over 16 kHz mono PCM16 frames. */
interface SttEngine {
    /** Loads models. Returns false when no usable model is available. */
    fun load(): Boolean

    /** Hot words (contact/app names) the engine should prefer. May be a no-op. */
    fun setVocabulary(words: List<String>)

    fun start(listener: SttListener)

    fun acceptAudio(frame: ShortArray)

    /** The current utterance ended: emit the final result through the listener. */
    fun finalizeUtterance()

    fun close()
}
