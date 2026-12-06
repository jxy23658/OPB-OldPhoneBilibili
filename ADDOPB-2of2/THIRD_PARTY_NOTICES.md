# Third-party notices

## QR Code generator library (Java)

This project includes a modified copy of the QR Code generator library by Project Nayuki.

- Source: https://www.nayuki.io/page/qr-code-generator-library
- Repository: https://github.com/nayuki/QR-Code-generator
- License: MIT

The files under src/com/retro/opb/qr/ are adapted from the Java implementation:
QrCode.java, QrSegment.java, BitBuffer.java, DataTooLongException.java.
Changes: package renamed, java.util.Objects replaced with a local helper, and
java.nio.charset.StandardCharsets replaced with String.getBytes("UTF-8") so the
code runs on Android 2.3 (API 9).

MIT License

Copyright (c) Project Nayuki. (MIT License)

Permission is hereby granted, free of charge, to any person obtaining a copy of
this software and associated documentation files (the "Software"), to deal in
the Software without restriction, including without limitation the rights to
use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of
the Software, and to permit persons to whom the Software is furnished to do so,
subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS
FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR
COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER
IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN
CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
