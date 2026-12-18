# Contributing to Alloy

Thanks for helping improve Alloy!

## Building and testing

Web studio and site:

```sh
npm ci
npm run build
npm test
```

Android app (JDK 21, Android SDK 36):

```sh
./gradlew testDebugUnitTest assembleDebug
```

See [AGENTS.md](AGENTS.md) for architecture rules and [docs/JSX-AUTHORING.md](docs/JSX-AUTHORING.md) for widget authoring guidelines.

## Contributor License Agreement

Alloy is released as free software under the [GNU General Public License v3.0 or later](LICENSE).

To keep the project sustainable—including allowing the maintainer to offer hosted services, commercial editions, or alternative licensing alongside the open-source release—by submitting a pull request, patch, issue attachment, or other contribution to this repository, you agree to the following terms:

1. **Right to contribute:** Your contribution is your original work (or you have full legal authority to submit it under these terms), and you are not violating any third-party copyright, patent, or confidentiality obligation.
2. **Copyright license grant:** You retain copyright in your contribution and grant Krishnanunni R (and his successors and assigns) a perpetual, worldwide, non-exclusive, no-charge, royalty-free, irrevocable copyright license to reproduce, prepare derivative works of, publicly display, publicly perform, sublicense, and distribute your contribution and derivative works under the GPL-3.0-or-later license **and** under any other open-source or commercial license.
3. **Patent license grant:** You grant Krishnanunni R (and recipients of software distributed by him) a perpetual, worldwide, non-exclusive, no-charge, royalty-free, irrevocable patent license to make, use, sell, offer for sale, import, and otherwise transfer your contribution, where such license applies only to patent claims licensable by you that are necessarily infringed by your contribution alone or in combination with the project.
4. **No warranty:** Unless required by law or agreed to in writing, you provide your contribution on an "AS IS" basis, without warranties or conditions of any kind.

If you are contributing on behalf of an employer, please make sure you have their permission to agree to these terms before opening a pull request.
