# Introduction
This API can be used to communicate with a Shimmer3 device via Bluetooth. A good starting point will be the [quick start guide](https://github.com/ShimmerResearch/ShimmerAndroidAPI/wiki/Quick-Start-Guide) and the [wiki](https://github.com/ShimmerResearch/ShimmerAndroidAPI/wiki). Also other important resource will be the [start guide for Android Studio 2024.2.1 Patch 2](https://github.com/ShimmerResearch/ShimmerAndroidAPI/wiki/Guide-for-Android-Studio-2024.2.1-Patch-2).


# ShimmerAndroidAPI 

The Shimmer Android API is currently in a BETA development state, users are free to use and provide feedback. 

The latest version can be found [here](https://github.com/ShimmerResearch/ShimmerAndroidAPI/releases).

We recommend first time users go through the [wiki](https://github.com/ShimmerResearch/ShimmerAndroidAPI/wiki). 

# Shimmer3R

Integration [notes](https://github.com/ShimmerResearch/ShimmerAndroidAPI/wiki/Shimmer3R-Integration-Notes)

# Important ~ Migration to Github Packages
With JFrog removing services we have migrated to using Github Packages. This would be a good [starting point](https://docs.github.com/en/packages/learn-github-packages/installing-a-package).
https://github.com/orgs/ShimmerResearch/packages?repo_name=ShimmerAndroidAPI 
with the following above we have made available the last two versions which were on JFrog 3.0.73 and 3.0.74

the following is also relevant that the Shimmer Java Android API is not a public repository
https://github.com/orgs/ShimmerResearch/packages?repo_name=Shimmer-Java-Android-API

In order to build the ShimmerAndroidInstrumentDriver, you will need to open its [build.gradle](https://github.com/ShimmerResearch/ShimmerAndroidAPI/blob/master/ShimmerAndroidInstrumentDriver/build.gradle) file, and update the below sections with your own GitHub user credentials (typically a username, and acccess token entered in the password field). Note that **both** maven {} blocks need to be updated.
````
allprojects {
    repositories {
        google()
        maven {
         // Update credentials here
        }
        maven {
         // Update credentials here
        }
````
Also, see [this page](https://github.com/ShimmerResearch/ShimmerAndroidAPI/wiki/Importing-Library-From-Github-Packages) for more details.


# Important ~ Migration to JFrog
With Bintray being sunset, we have migrated to the use of JFrog. Should you face any problems please do not hesitate to contact us. We apologize for any inconvenience caused.

# JFrog Gradle Settings
The gradle file for the example ShimmerBasicExample has been updated accordingly to the following:-

repositories:-

```
maven {
 url 'https://shimmersensing.jfrog.io/artifactory/ShimmerAPI'
}
```
dependencies:-
```
compile(group: 'com.shimmersensing', name: 'ShimmerAndroidInstrumentDriver', version: '3.0.71Beta', ext: 'aar')
implementation (group: 'com.shimmersensing', name: 'ShimmerBluetoothManager', version:'0.9.42beta'){
    // excluding org.json which is provided by Android
    exclude group: 'io.netty'
    exclude group: 'com.google.protobuf'
    exclude group: 'org.apache.commons.math'
}
implementation (group: 'com.shimmersensing', name: 'ShimmerDriver', version:'0.9.138beta'){
    // excluding org.json which is provided by Android
    exclude group: 'io.netty'
    exclude group: 'com.google.protobuf'
    exclude group: 'org.apache.commons.math'
}
```

For further info
https://shimmersensing.jfrog.io/ui/repos/tree/General/ShimmerAPI%2Fcom%2Fshimmersensing%2FShimmerBluetoothManager
https://shimmersensing.jfrog.io/ui/repos/tree/General/ShimmerAPI%2Fcom%2Fshimmersensing%2FShimmerDriver
https://shimmersensing.jfrog.io/ui/repos/tree/General/ShimmerAPI%2Fcom%2Fshimmersensing%2FShimmerAndroidInstrumentDriver

# Bintray Sunset
The following ways of getting the library is **deprecated**
repositories:-

```
 maven {
        url  "http://dl.bintray.com/shimmerengineering/Shimmer"
    }
```
dependencies:-
```
compile 'ShimmerAndroidInstrumentDriver:ShimmerAndroidInstrumentDriver:3.0.69Beta_AA-245_AA-246'
```







# Hardware tests
The Android API can be tested on a phone against real Shimmer3 and Shimmer3R units with one command: see [tools/hil/README.md](tools/hil/README.md).
