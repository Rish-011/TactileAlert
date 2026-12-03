# Bundled YAMNet

Source: https://storage.googleapis.com/download.tensorflow.org/models/tflite/task_library/audio_classification/android/lite-model_yamnet_classification_tflite_1.tflite

Publisher: TensorFlow / Google. Model: YAMNet classification TFLite v1, Apache-2.0. The label list is extracted from the model's own metadata archive (521 classes), not inferred or invented.

SHA-256: `10c95ea3eb9a7bb4cb8bddf6feb023250381008177ac162ce169694d05c317de`

Input: 16 kHz mono float PCM. The standard model requires 15,600 samples (975 ms) to compute its 960 ms analysis window; this app advances 7,680 samples (480 ms), giving 50% overlap of analysis windows. This is a deliberate correction to interpreting the requested 0.96 s as the raw tensor length. No resampling or invented output scores. Full audio is held only in a rolling memory buffer.

The Interpreter API is supplied by LiteRT (the current name for TensorFlow Lite), bundled in the APK; it does not use Google Play services or downloads. Event thresholds are tunable hypotheses. The model is not a certified alarm detector and may miss events or report false positives. No accuracy claims.

References: https://www.tensorflow.org/hub/tutorials/yamnet and https://developers.google.com/edge/litert/android


## Optional long-message summarization (v1.1)

Bundled model: sentence-transformers/all-MiniLM-L6-v2, quantized ONNX `model_qint8_arm64.onnx`, revision `1110a243fdf4706b3f48f1d95db1a4f5529b4d41`. Model card and Apache-2.0 declaration: https://huggingface.co/sentence-transformers/all-MiniLM-L6-v2 . Exact asset URLs, byte counts and SHA-256 hashes are in `app/src/main/assets/minilm/provenance.json`. The model is 23,026,053 bytes; vocabulary 231,508 bytes. The Apache license is included in THIRD_PARTY_APACHE_LICENSE.txt.

Inference uses ONNX Runtime Android 1.23.2 (MIT; THIRD_PARTY_ONNX_LICENSE.txt), with two CPU threads. No cloud API, runtime model download or INTERNET permission. A Kotlin BERT uncased WordPiece tokenizer uses the supplied vocabulary. Each sentence is bounded to 256 tokens; output token embeddings are mean-pooled. Normalized sentence embeddings rank original sentences by centroid similarity, with a small numerical-detail preference. This is an experimental extractive summarizer built on a pretrained embedding model, not a generative language model. It selects original wording and cannot guarantee that the selected sentence contains every important fact.

Input is bounded to the notification's 4,096 characters, at most 32 chunks of 240 characters. The selected excerpt is at most 180 characters; haptic content uses the configured text limit (maximum 40) with a word-boundary cut, prefixed by up to three sender initials as in ordinary SHORT_TEXT. English/Latin-script text only; other scripts fall back to the ordinary short excerpt. The identity pattern is queued immediately, before inference. At most one automatic summary runs at a time; busy, unsupported, failing or timed-out inference falls back to the original short excerpt. The timeout is 5 seconds and cancellation is checked between native inference calls. No text or embeddings are saved. ONNX Runtime may retain model weights in process memory, and a model copy is stored in the app's no-backup directory.
