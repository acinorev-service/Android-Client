package ru.fet1sov.akinorev.ui.icons

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class AppIconKind {
    Home,
    Notifications,
    Messages,
    Community,
    Games,
    Logotype,
    Emojis,
    Settings,
    Appearance,
    Account,
    Diamond,
    ChevronRight,
    ArrowLeft,
    Plus,
    Trashbin,
    Logout,
    Play,
    Cross,
    People,
    Joystick,
    ArrowRight,
    Eye,
    Expand,
    Collapse,
    Copy,
    Users,
    CloudOff,
    Refresh,
    Search,
    Close,
    Heart,
    Repost,
    Share,
    Flag,
    Pin,
    Calendar,
    Phone,
    Block,
    Lock,
    Check,
    Send,
    ArrowDown,
    Download,
    Reply,
    Battery,
    Monitor,
    More,
    Wrench,
    Pencil,
    GroupAdd,
    UserAdd,
    Notes,
    Microphone,
    File,
    Crown,
    Pause,
    Music,
    Globe,
    Inventory,
    Wallet,
    Qr,
    Keyboard,
}

@Composable
fun AppIcon(
    kind: AppIconKind,
    tint: Color,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    size: Dp = 24.dp,
    aspectRatio: Float = 1f,
) {
    val vector = kind.toVector()
    if (vector != null) {
        Icon(
            imageVector = vector,
            contentDescription = contentDescription,
            tint = tint,
            modifier = modifier.size(width = size, height = size / aspectRatio),
        )
    } else {
        NavIconImage(
            kind = kind.toNavIconKind(),
            tint = tint,
            modifier = modifier,
        )
    }
}

private fun AppIconKind.toVector(): ImageVector? = when (this) {
    AppIconKind.Notifications -> AppIcons.Bell
    AppIconKind.Messages -> AppIcons.Chat
    AppIconKind.Community -> AppIcons.Unity
    AppIconKind.Games -> AppIcons.Gamepad
    AppIconKind.Emojis -> AppIcons.Emoji
    AppIconKind.Settings -> AppIcons.Gear
    AppIconKind.Appearance -> AppIcons.Pen
    AppIconKind.Account -> AppIcons.Person
    AppIconKind.Diamond -> AppIcons.Diamond
    AppIconKind.ChevronRight -> AppIcons.ChevronRight
    AppIconKind.ArrowLeft -> AppIcons.ArrowLeft
    AppIconKind.Plus -> AppIcons.Plus
    AppIconKind.Trashbin -> AppIcons.Trashbin
    AppIconKind.Logout -> AppIcons.DoorOut
    AppIconKind.Monitor -> AppIcons.Monitor
    AppIconKind.More -> AppIcons.More
    AppIconKind.Wrench -> AppIcons.Wrench
    AppIconKind.Pencil -> AppIcons.Pencil
    AppIconKind.GroupAdd -> AppIcons.GroupAdd
    AppIconKind.UserAdd -> AppIcons.UserAdd
    AppIconKind.Notes -> AppIcons.Notes
    AppIconKind.Microphone -> AppIcons.Microphone
    AppIconKind.File -> AppIcons.File
    AppIconKind.Crown -> AppIcons.Crown
    AppIconKind.Pause -> AppIcons.Pause
    AppIconKind.Music -> AppIcons.Music
    AppIconKind.Play -> AppIcons.Play
    AppIconKind.Cross -> AppIcons.Cross
    AppIconKind.People -> AppIcons.People
    AppIconKind.Joystick -> AppIcons.Joystick
    AppIconKind.ArrowRight -> AppIcons.ArrowRight
    AppIconKind.Eye -> AppIcons.Eye
    AppIconKind.Expand -> AppIcons.Expand
    AppIconKind.Collapse -> AppIcons.Collapse
    AppIconKind.Copy -> AppIcons.Copy
    AppIconKind.Users -> AppIcons.Users
    AppIconKind.CloudOff -> AppIcons.CloudOff
    AppIconKind.Refresh -> AppIcons.Refresh
    AppIconKind.Search -> AppIcons.Search
    AppIconKind.Close -> AppIcons.Close
    AppIconKind.Heart -> AppIcons.Heart
    AppIconKind.Repost -> AppIcons.Repost
    AppIconKind.Share -> AppIcons.Share
    AppIconKind.Flag -> AppIcons.Flag
    AppIconKind.Pin -> AppIcons.Pin
    AppIconKind.Calendar -> AppIcons.Calendar
    AppIconKind.Phone -> AppIcons.Phone
    AppIconKind.Block -> AppIcons.Block
    AppIconKind.Lock -> AppIcons.Lock
    AppIconKind.Check -> AppIcons.Check
    AppIconKind.Send -> AppIcons.Send
    AppIconKind.ArrowDown -> AppIcons.ArrowDown
    AppIconKind.Download -> AppIcons.Download
    AppIconKind.Reply -> AppIcons.Reply
    AppIconKind.Battery -> AppIcons.Battery
    AppIconKind.Globe -> AppIcons.Globe
    AppIconKind.Inventory -> AppIcons.Inventory
    AppIconKind.Wallet -> AppIcons.Wallet
    AppIconKind.Qr -> AppIcons.Qr
    AppIconKind.Keyboard -> AppIcons.Keyboard
    AppIconKind.Home,
    AppIconKind.Logotype,
    -> null
}

private fun AppIconKind.toNavIconKind(): NavIconKind = when (this) {
    AppIconKind.Logotype -> NavIconKind.Logotype
    else -> NavIconKind.Home
}

object AppIcons {
    val Bell: ImageVector by lazy {
        vector(
            viewport = 24f,
            BellBody,
            BellClapper,
        )
    }

    val Chat: ImageVector by lazy {
        vector(
            viewport = 24f,
            ChatBody,
        )
    }

    val Unity: ImageVector by lazy {
        vector(
            viewport = 502.648f,
            UnityTopCircle,
            UnityBody,
            UnitySideCircle,
            UnityLeftCircle,
        )
    }

    val Gamepad: ImageVector by lazy {
        vector(
            viewport = 32f,
            GamepadBody,
            GamepadDpad,
            GamepadAction,
        )
    }

    val Emoji: ImageVector by lazy {
        vector(
            viewport = 32f,
            EmojiFace,
        )
    }

    val Gear: ImageVector by lazy {
        vector(
            viewport = 36f,
            GearBody,
        )
    }

    val Pen: ImageVector by lazy {
        vector(
            viewport = 36f,
            PenBody,
        )
    }

    val Person: ImageVector by lazy {
        vector(
            viewport = 24f,
            PersonHead,
            PersonBody,
        )
    }

    val Diamond: ImageVector by lazy {
        vector(
            viewport = 24f,
            DiamondBody,
        )
    }

    val DoorOut: ImageVector by lazy {
        vector(
            viewport = 24f,
            DoorOutArrow,
            DoorOutDoor,
        )
    }

    val ChevronRight: ImageVector by lazy {
        vector(
            viewport = 24f,
            VectorShape("M9 6L15 12L9 18L9 15.4L12.4 12L9 8.6Z"),
        )
    }

    val ArrowLeft: ImageVector by lazy {
        vector(
            viewport = 24f,
            VectorShape(
                "M16.0605 2.45401C16.3418 2.7353 16.4997 3.11676 16.4997 3.51451C16.4997 3.91226 16.3418 4.29372 " +
                    "16.0605 4.57501L8.6355 12L16.0605 19.425C16.3337 19.7079 16.4849 20.0868 16.4815 20.4801" +
                    "C16.4781 20.8734 16.3203 21.2496 16.0422 21.5277C15.7641 21.8059 15.3879 21.9636 14.9946 21.967" +
                    "C14.6013 21.9704 14.2224 21.8192 13.9395 21.546L5.454 13.0605C5.17279 12.7792 5.01482 12.3978 " +
                    "5.01482 12C5.01482 11.6023 5.17279 11.2208 5.454 10.9395L13.9395 2.45401C14.2208 2.1728 " +
                    "14.6022 2.01483 15 2.01483C15.3977 2.01483 15.7792 2.1728 16.0605 2.45401Z",
            ),
        )
    }

    val Plus: ImageVector by lazy {
        vector(
            viewport = 24f,
            VectorShape(
                "M11 5C11 4.44772 11.4477 4 12 4C12.5523 4 13 4.44772 13 5V11H19C19.5523 11 20 11.4477 20 12" +
                    "C20 12.5523 19.5523 13 19 13H13V19C13 19.5523 12.5523 20 12 20C11.4477 20 11 19.5523 11 19V13" +
                    "H5C4.44772 13 4 12.5523 4 12C4 11.4477 4.44772 11 5 11H11V5Z",
            ),
        )
    }

    val Trashbin: ImageVector by lazy {
        vector(
            viewport = 24f,
            TrashbinLid,
            TrashbinLidStroke,
            TrashbinHandle,
            TrashbinBarLeft,
            TrashbinBarRight,
        )
    }

    val Play: ImageVector by lazy {
        vector(
            viewport = 24f,
            VectorShape(
                "M8 5.14v13.72c0 .79.87 1.27 1.53.81l10.05-6.86c.56-.38.56-1.24 0-1.62" +
                    "L9.53 4.33C8.87 3.87 8 4.35 8 5.14Z",
            ),
        )
    }

    val Cross: ImageVector by lazy {
        ImageVector.Builder(
            name = "app_icon",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 25f,
            viewportHeight = 25f,
        ).apply {
            addGroup(translationX = -469f, translationY = -1041f)
            addPath(
                pathData = PathParser().parsePathString(CrossBody).toNodes(),
                fill = SolidColor(Color.Black),
            )
            clearGroup()
        }.build()
    }

    val People: ImageVector by lazy {
        vector(
            viewport = 32f,
            PeopleHead,
            PeopleBody,
        )
    }

    val Joystick: ImageVector by lazy {
        vectorSized(
            viewportWidth = 36f,
            viewportHeight = 33f,
            VectorShape(JoystickBody),
        )
    }

    val ArrowRight: ImageVector by lazy {
        vector(
            viewport = 24f,
            ArrowRightBody,
        )
    }

    val Eye: ImageVector by lazy {
        vector(
            viewport = 24f,
            VectorShape(
                "M12 4.5C7 4.5 3 9 2 12c1 3 5 7.5 10 7.5S21 15 22 12c-1-3-5-7.5-10-7.5z" +
                    "m0 13a4.5 4.5 0 1 1 0-9 4.5 4.5 0 0 1 0 9z" +
                    "m0-2.5a2 2 0 1 0 0-4 2 2 0 0 0 0 4z",
                PathFillType.EvenOdd,
            ),
        )
    }

    val Expand: ImageVector by lazy {
        vector(
            viewport = 24f,
            VectorShape("M4 9V4h5M20 9V4h-5M4 15v5h5M20 15v5h-5", strokeWidth = 2f),
        )
    }

    val Collapse: ImageVector by lazy {
        vector(
            viewport = 24f,
            VectorShape("M9 4v5H4M15 4v5h5M9 20v-5H4M15 20v-5h5", strokeWidth = 2f),
        )
    }

    val Copy: ImageVector by lazy {
        vector(
            viewport = 24f,
            VectorShape("M9 9h10v10H9z", strokeWidth = 2f),
            VectorShape("M6 15H4V4h12v2", strokeWidth = 2f),
        )
    }

    val Users: ImageVector by lazy {
        vector(
            viewport = 24f,
            VectorShape("M8 11a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7Z", PathFillType.EvenOdd),
            VectorShape("M1.5 20a6.5 6.5 0 0 1 13 0Z", PathFillType.EvenOdd),
            VectorShape("M16 11.5a3 3 0 1 0 0-6", strokeWidth = 2f),
            VectorShape("M17.5 13.5c3 0 5 2.3 5 6h-4.6", strokeWidth = 2f),
        )
    }

    val CloudOff: ImageVector by lazy {
        vector(
            viewport = 24f,
            VectorShape("M3 3l18 18", strokeWidth = 2f),
            VectorShape(
                "M7.5 18a4.5 4.5 0 0 1-.4-8.98M10.5 18h7a3.5 3.5 0 0 0 2.2-6.22M9 9a5.5 5.5 0 0 1 8 4.3",
                strokeWidth = 2f,
            ),
        )
    }

    val Refresh: ImageVector by lazy {
        vector(
            viewport = 24f,
            VectorShape("M20 12a8 8 0 1 1-2.34-5.66", strokeWidth = 2f),
            VectorShape("M20 4v5h-5", strokeWidth = 2f),
        )
    }

    val Search: ImageVector by lazy {
        vector(
            viewport = 24f,
            VectorShape("M10.5 4a6.5 6.5 0 1 0 0 13 6.5 6.5 0 0 0 0-13", strokeWidth = 2f),
            VectorShape("M15.4 15.4L21 21", strokeWidth = 2f),
        )
    }

    val Close: ImageVector by lazy {
        vector(
            viewport = 24f,
            VectorShape("M5 5l14 14M19 5L5 19", strokeWidth = 2f),
        )
    }

    val Heart: ImageVector by lazy {
        vector(
            viewport = 16f,
            HeartBody,
        )
    }

    val Repost: ImageVector by lazy {
        vector(
            viewport = 20f,
            RepostBody,
        )
    }

    val Share: ImageVector by lazy {
        vector(
            viewport = 32f,
            ShareBody,
        )
    }

    val Flag: ImageVector by lazy {
        vector(
            viewport = 24f,
            FlagBody,
        )
    }

    val Pin: ImageVector by lazy {
        vector(
            viewport = 24f,
            PinBody,
        )
    }

    val More: ImageVector by lazy {
        vector(
            viewport = 16f,
            MoreTopDot,
            MoreMiddleDot,
            MoreBottomDot,
        )
    }

    val Wrench: ImageVector by lazy {
        vector(
            viewport = 64f,
            WrenchShape,
        )
    }

    val Pencil: ImageVector by lazy {
        vector(
            viewport = 36f,
            PencilShape,
        )
    }

    val GroupAdd: ImageVector by lazy {
        vector(
            viewport = 24f,
            GroupAddShape,
        )
    }

    val UserAdd: ImageVector by lazy {
        vector(
            viewport = 24f,
            UserAddHead,
            UserAddPlusVertical,
            UserAddPlusHorizontal,
            UserAddBody,
        )
    }

    val Calendar: ImageVector by lazy {
        vector(
            viewport = 48f,
            CalendarHeader,
            CalendarBody,
        )
    }

    val Phone: ImageVector by lazy {
        vectorSized(
            viewportWidth = 19f,
            viewportHeight = 26f,
            PhoneBody,
        )
    }

    val Monitor: ImageVector by lazy {
        vector(
            viewport = 24f,
            MonitorBody,
        )
    }

    val Block: ImageVector by lazy {
        vector(
            viewport = 1000f,
            BlockBody,
        )
    }

    val Lock: ImageVector by lazy {
        vector(
            viewport = 24f,
            LockBody,
        )
    }

    val Check: ImageVector by lazy {
        vector(
            viewport = 24f,
            VectorShape("M20 6L9 17l-5-5", strokeWidth = 2.5f),
        )
    }

    val Send: ImageVector by lazy {
        vector(
            viewport = 24f,
            VectorShape("M2.01 21L23 12 2.01 3l-.03 7 15.015 2L1.98 14l.03 7z"),
        )
    }

    val ArrowDown: ImageVector by lazy {
        vector(
            viewport = 24f,
            VectorShape(
                "M12 19.5C11.6023 19.5 11.2208 19.3417 10.9395 19.0604L3.51451 11.6437" +
                    "C3.2333 11.3625 3.07533 10.981 3.07533 10.5833C3.07533 10.1855 3.2333 9.80408 " +
                    "3.51451 9.52287C3.7958 9.24166 4.17725 9.08369 4.575 9.08369C4.97275 9.08369 " +
                    "5.35421 9.24166 5.6355 9.52287L12 15.8871L18.3745 9.52287C18.6557 9.24166 " +
                    "19.0372 9.08369 19.4349 9.08369C19.8327 9.08369 20.2141 9.24166 20.4954 9.52287" +
                    "C20.7766 9.80408 20.9345 10.1855 20.9345 10.5833C20.9345 10.981 20.7766 11.3625 " +
                    "20.4954 11.6437L13.0704 19.0604C12.7892 19.3417 12.4077 19.5 12.01 19.5H12Z",
            ),
        )
    }

    val Download: ImageVector by lazy {
        vector(
            viewport = 24f,
            VectorShape("M5 20h14v-2H5v2zM19 9h-4V3H9v6H5l7 7 7-7z"),
        )
    }

    val Reply: ImageVector by lazy {
        vector(
            viewport = 32f,
            VectorShape(
                "M3.488 15.136q0 0.96 0.8 1.472l10.72 7.136q0.416 0.288 0.896 0.32t0.928-0.224 " +
                    "0.704-0.672 0.256-0.896v-3.584q3.456 0 6.208 1.984t3.872 5.152q0.64-1.792 " +
                    "0.64-3.552 0-2.912-1.44-5.376t-3.904-3.904-5.376-1.44v-3.584q0-0.48-0.256-0.896" +
                    "t-0.704-0.672-0.928-0.224-0.896 0.32l-10.72 7.136q-0.8 0.512-0.8 1.504z",
            ),
        )
    }

    val Battery: ImageVector by lazy {
        vector(
            viewport = 64f,
            VectorShape(
                "M60 20h-4v-4.031c0-2.211-1.789-4-4-4H4c-2.211 0-4 1.789-4 4V48c0 2.211 1.789 4 4 4" +
                    "h48c2.211 0 4-1.789 4-4v-4h4c2.211 0 4-1.789 4-4V24c0-2.211-1.789-4-4-4z" +
                    "M32 40H12V24h28L32 40z",
            ),
        )
    }

    val Notes: ImageVector by lazy {
        vector(
            viewport = 30f,
            VectorShape(
                "M22 0 L8 0 C5.791 0 4 1.791 4 4 L4 26 C4 28.209 5.791 30 8 30 L15 23 L22 30" +
                    "C24.209 30 26 28.209 26 26 L26 4 C26 1.791 24.209 0 22 0 Z",
            ),
        )
    }

    val Microphone: ImageVector by lazy {
        vector(
            viewport = 64f,
            VectorShape(
                "M32 44c6.629 0 12-5.371 12-12V12c0-6.629-5.371-12-12-12S20 5.371 20 12v20" +
                    "C20 38.629 25.371 44 32 44z",
            ),
            VectorShape(
                "M52 28c-2.211 0-4 1.789-4 4c0 8.836-7.164 16-16 16s-16-7.164-16-16" +
                    "c0-2.211-1.789-4-4-4s-4 1.789-4 4c0 11.887 8.656 21.73 20 23.641V60" +
                    "c0 2.211 1.789 4 4 4s4-1.789 4-4v-4.359C47.344 53.73 56 43.887 56 32" +
                    "C56 29.789 54.211 28 52 28z",
            ),
        )
    }

    val File: ImageVector by lazy {
        vector(
            viewport = 24f,
            VectorShape(
                "M19 9V17.8C19 18.9201 19 19.4802 18.782 19.908C18.5903 20.2843 18.2843 20.5903 " +
                    "17.908 20.782C17.4802 21 16.9201 21 15.8 21H8.2C7.07989 21 6.51984 21 6.09202 20.782" +
                    "C5.71569 20.5903 5.40973 20.2843 5.21799 19.908C5 19.4802 5 18.9201 5 17.8V6.2" +
                    "C5 5.07989 5 4.51984 5.21799 4.09202C5.40973 3.71569 5.71569 3.40973 6.09202 3.21799" +
                    "C6.51984 3 7.0799 3 8.2 3H13M19 9L13 3M19 9H14C13.4477 9 13 8.55228 13 8V3",
                strokeWidth = 2f,
            ),
        )
    }

    val Crown: ImageVector by lazy {
        vector(
            viewport = 277.366f,
            VectorShape(
                "M257.799 55.704c-7.706-3.866-17.016-2.36-23.111 3.734l-39.2 39.201l-38.526-86.757" +
                    "C153.753 4.657 146.589 0 138.683 0s-15.07 4.657-18.278 11.883L81.878 98.64l-39.2-39.201" +
                    "c-6.094-6.093-15.405-7.6-23.111-3.733C11.864 59.569 7.502 67.935 8.745 76.463l17.879 122.785" +
                    "c1.431 9.829 9.858 17.118 19.791 17.118h184.536c9.933 0 18.36-7.289 19.791-17.118" +
                    "l17.88-122.786C269.864 67.934 265.502 59.568 257.799 55.704z",
            ),
            VectorShape(
                "M230.951 237.366H46.415c-11.046 0-20 8.954-20 20s8.954 20 20 20h184.536" +
                    "c11.046 0 20-8.954 20-20S241.997 237.366 230.951 237.366z",
            ),
        )
    }

    val Pause: ImageVector by lazy {
        vector(
            viewport = 24f,
            VectorShape("M7 5h3.2v14H7zM13.8 5H17v14h-3.2z"),
        )
    }

    val Music: ImageVector by lazy {
        vector(
            viewport = 24f,
            VectorShape(
                "M9 18V5l12-2v13",
                strokeWidth = 1.8f,
            ),
            VectorShape(
                "M6 18a3 3 0 1 0 0.01 0z",
                strokeWidth = 1.8f,
            ),
            VectorShape(
                "M18 16a3 3 0 1 0 0.01 0z",
                strokeWidth = 1.8f,
            ),
        )
    }

    val Globe: ImageVector by lazy {
        vector(
            viewport = 92f,
            VectorShape(GlobeBody),
        )
    }

    val Inventory: ImageVector by lazy {
        vector(
            viewport = 24f,
            VectorShape(
                "M0 4.6A2.6 2.6 0 0 1 2.6 2h18.8A2.6 2.6 0 0 1 24 4.6v.8A2.6 2.6 0 0 1 21.4 8H21" +
                    "v10.6c0 1.33-1.07 2.4-2.4 2.4H5.4C4.07 21 3 19.93 3 18.6V8h-.4A2.6 2.6 0 0 1 0 5.4v-.8Z" +
                    "M2.6 4a.6.6 0 0 0-.6.6v.8a.6.6 0 0 0 .6.6h18.8a.6.6 0 0 0 .6-.6v-.8a.6.6 0 0 0-.6-.6H2.6Z" +
                    "M8 10a1 1 0 1 0 0 2h8a1 1 0 1 0 0-2H8Z",
                PathFillType.EvenOdd,
            ),
        )
    }

    val Wallet: ImageVector by lazy {
        vector(
            viewport = 24f,
            VectorShape(
                "M4 7.5A2.5 2.5 0 0 1 6.5 5h11A2.5 2.5 0 0 1 20 7.5v9a2.5 2.5 0 0 1-2.5 2.5h-11A2.5 2.5 0 0 1 4 16.5v-9Z",
                strokeWidth = 1.8f,
            ),
            VectorShape(
                "M16 10h4v4h-4a2 2 0 0 1 0-4Z",
                strokeWidth = 1.8f,
            ),
        )
    }

    val Keyboard: ImageVector by lazy {
        vector(
            viewport = 24f,
            VectorShape(
                "M8 5H16C18.8284 5 20.2426 5 21.1213 5.87868C22 6.75736 22 8.17157 22 11V13C22 15.8284 22 17.2426 " +
                    "21.1213 18.1213C20.2426 19 18.8284 19 16 19H8C5.17157 19 3.75736 19 2.87868 18.1213C2 17.2426 2 15.8284 " +
                    "2 13V11C2 8.17157 2 6.75736 2.87868 5.87868C3.75736 5 5.17157 5 8 5ZM6 10C6.55228 10 7 9.55228 7 9C7 " +
                    "8.44772 6.55228 8 6 8C5.44772 8 5 8.44772 5 9C5 9.55228 5.44772 10 6 10ZM6 13C6.55228 13 7 12.5523 7 " +
                    "12C7 11.4477 6.55228 11 6 11C5.44772 11 5 11.4477 5 12C5 12.5523 5.44772 13 6 13ZM9 13C9.55228 13 10 " +
                    "12.5523 10 12C10 11.4477 9.55228 11 9 11C8.44772 11 8 11.4477 8 12C8 12.5523 8.44772 13 9 13ZM9 " +
                    "10C9.55228 10 10 9.55228 10 9C10 8.44772 9.55228 8 9 8C8.44772 8 8 8.44772 8 9C8 9.55228 8.44772 10 " +
                    "9 10ZM12 10C12.5523 10 13 9.55228 13 9C13 8.44772 12.5523 8 12 8C11.4477 8 11 8.44772 11 9C11 " +
                    "9.55228 11.4477 10 12 10ZM12 13C12.5523 13 13 12.5523 13 12C13 11.4477 12.5523 11 12 11C11.4477 11 11 " +
                    "11.4477 11 12C11 12.5523 11.4477 13 12 13ZM15 10C15.5523 10 16 9.55228 16 9C16 8.44772 15.5523 8 15 " +
                    "8C14.4477 8 14 8.44772 14 9C14 9.55228 14.4477 10 15 10ZM15 13C15.5523 13 16 12.5523 16 12C16 11.4477 " +
                    "15.5523 11 15 11C14.4477 11 14 11.4477 14 12C14 12.5523 14.4477 13 15 13ZM18 10C18.5523 10 19 " +
                    "9.55228 19 9C19 8.44772 18.5523 8 18 8C17.4477 8 17 8.44772 17 9C17 9.55228 17.4477 10 18 10ZM18 " +
                    "13C18.5523 13 19 12.5523 19 12C19 11.4477 18.5523 11 18 11C17.4477 11 17 11.4477 17 12C17 12.5523 " +
                    "17.4477 13 18 13ZM17.75 16C17.75 16.4142 17.4142 16.75 17 16.75H7C6.58579 16.75 6.25 16.4142 6.25 " +
                    "16C6.25 15.5858 6.58579 15.25 7 15.25H17C17.4142 15.25 17.75 15.5858 17.75 16Z",
                PathFillType.EvenOdd,
            ),
        )
    }

    val Qr: ImageVector by lazy {
        vector(
            viewport = 36f,
            VectorShape("M5.6 4A1.6 1.6 0 0 0 4 5.6V12h8V4ZM10 10H6V6h4Z"),
            VectorShape("M4 30.4A1.6 1.6 0 0 0 5.6 32H12V24H4ZM6 26h4v4H6Z"),
            VectorShape("M24 32h6.4A1.6 1.6 0 0 0 32 30.4V24H24Zm2-6h4v4H26Z"),
            VectorShape("M30.4 4H24v8h8V5.6A1.6 1.6 0 0 0 30.4 4ZM30 10H26V6h4Z"),
            VectorShape("M20 10L20 8L16 8L16 12L18 12L18 10Z"),
            VectorShape("M12 12H14V14H12Z"),
            VectorShape("M14 14H18V16H14Z"),
            VectorShape("M20 6L20 8L22 8L22 4L14 4L14 8L16 8L16 6Z"),
            VectorShape("M4 14H6V18H4Z"),
            VectorShape("M12 16L12 18L10 18L10 14L8 14L8 18L6 18L6 20L4 20L4 22L8 22L8 20L10 20L10 22L12 22L12 20L14 20L14 16Z"),
            VectorShape("M20 16L22 16L22 18L24 18L24 16L26 16L26 14L22 14L22 10L20 10L20 12L18 12L18 14L20 14Z"),
            VectorShape("M18 30L14 30L14 32L22 32L22 30L20 30L20 28L18 28Z"),
            VectorShape("M22 20L22 18L20 18L20 16L18 16L18 18L16 18L16 20L18 20L18 22L20 22L20 20Z"),
            VectorShape("M30 20H32V22H30Z"),
            VectorShape("M22 20H28V22H22Z"),
            VectorShape("M30 14L28 14L28 16L26 16L26 18L28 18L28 20L30 20L30 18L32 18L32 16L30 16Z"),
            VectorShape("M20 22H22V28H20Z"),
            VectorShape("M14 28L16 28L16 26L18 26L18 24L16 24L16 20L14 20Z"),
        )
    }
}

private class VectorShape(
    val data: String,
    val fillType: PathFillType = PathFillType.NonZero,
    val strokeWidth: Float? = null,
)

private fun vector(
    viewport: Float,
    vararg shapes: VectorShape,
): ImageVector = vectorSized(
    viewportWidth = viewport,
    viewportHeight = viewport,
    shapes = shapes,
)

private fun vectorSized(
    viewportWidth: Float,
    viewportHeight: Float,
    vararg shapes: VectorShape,
): ImageVector = ImageVector.Builder(
    name = "app_icon",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = viewportWidth,
    viewportHeight = viewportHeight,
).apply {
    shapes.forEach { shape ->
        val nodes = PathParser().parsePathString(shape.data).toNodes()
        if (shape.strokeWidth == null) {
            addPath(
                pathData = nodes,
                pathFillType = shape.fillType,
                fill = SolidColor(Color.Black),
            )
        } else {
            addPath(
                pathData = nodes,
                pathFillType = shape.fillType,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = shape.strokeWidth,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }
}.build()

private val BellBody = VectorShape(
    "M7.25036 4.66355C8.1201 3.36729 9.62323 2 12.0001 2C14.377 2 15.8802 3.36729 16.7499 4.66355" +
        "C17.6075 5.94174 17.9254 7.2474 17.9712 7.44762C17.9776 7.47579 17.9823 7.49925 17.9854 7.51539" +
        "L19.5201 15.4288C19.8792 17.2803 18.461 19 16.575 19H7.42528C5.53928 19 4.12108 17.2803 4.48016 15.4288" +
        "L6.01489 7.51539C6.01802 7.49925 6.02265 7.47579 6.0291 7.44762C6.07491 7.2474 6.39275 5.94174 7.25036 4.66355Z",
    PathFillType.EvenOdd,
)

private val BellClapper = VectorShape(
    "M8.51367 20C8.76564 20.4807 9.1515 20.9831 9.73654 21.3672C10.3463 21.7675 11.1131 22 12.0466 22" +
        "C12.98 22 13.7468 21.7675 14.3566 21.3672C14.9416 20.9831 15.3275 20.4807 15.5795 20H8.51367Z",
    PathFillType.EvenOdd,
)

private val ChatBody = VectorShape(
    "M22 10.787c0 4.854-4.253 8.788-9.5 8.788a10.22 10.22 0 0 1-2.684-.355c-1.881 1.241-4.233 1.617-5.485 1.73" +
        "-.286.027-.434-.347-.24-.559.595-.65 1.431-1.803 1.715-3.368C4.073 15.43 3 13.225 3 10.787 3 5.934 7.253 2 12.5 2" +
        "S22 5.934 22 10.787z",
    PathFillType.EvenOdd,
)

private val UnityTopCircle = VectorShape(
    "M250.399 32.855A58.694 58.694 0 1 0 250.399 150.243A58.694 58.694 0 1 0 250.399 32.855Z",
)

private val UnityBody = VectorShape(
    "M455.861,253.028l-54.703-11.411c-18.637-3.904-37.037,4.638-46.765,19.824 " +
        "c-9.448-4.853-19.608-9.038-30.415-12.511v-32.529c0.022-24.612-20.126-44.738-44.651-44.738h-55.933 " +
        "c-24.655,0-44.716,20.126-44.716,44.738v32.701c-10.699,3.408-20.751,7.593-30.264,12.468 " +
        "c-9.728-15.251-28.15-23.857-46.809-19.953l-54.747,11.411c-24.03,5.026-39.626,28.862-34.6,52.978l13.741,65.64 " +
        "c4.983,24.051,28.84,39.647,52.892,34.621l17.321-3.624c8.671,12.813,20.665,24.569,36.023,34.621 " +
        "c31.989,20.967,74.247,32.529,119.092,32.529c68.617,0,127.721-27.589,154.943-67.215l17.602,3.689 " +
        "c24.03,5.004,47.887-10.57,52.87-34.621l13.762-65.64C495.508,281.89,479.912,258.054,455.861,253.028z " +
        "M251.305,447.381 c-40.51,0-78.475-10.203-106.797-28.862c-9.707-6.342-17.753-13.395-24.202-20.945l13.266-2.783 " +
        "c24.073-5.004,39.669-28.84,34.643-52.913l-12.317-59.018c7.183-3.861,14.733-7.248,22.757-10.138v10.764 " +
        "c0,24.569,20.104,44.695,44.716,44.695h55.933c24.548,0,44.652-20.147,44.652-44.695v-11.325 " +
        "c8.175,2.912,15.854,6.256,22.973,10.052L334.439,341.9c-4.983,24.073,10.591,47.909,34.664,52.913l13.395,2.804 " +
        "C357.52,427.191,308.101,447.381,251.305,447.381z",
)

private val UnitySideCircle = VectorShape(
    "M443.954 110.014A58.694 58.694 0 1 0 443.954 227.402A58.694 58.694 0 1 0 443.954 110.014Z",
)

private val UnityLeftCircle = VectorShape(
    "M70.736,226.172c31.752-6.644,52.029-37.77,45.471-69.501 " +
        "c-6.687-31.709-37.749-52.072-69.523-45.428c-31.709,6.622-52.072,37.727-45.428,69.458 " +
        "C7.879,212.453,38.984,232.795,70.736,226.172z",
)

private val GamepadBody = VectorShape(
    "M22.7879 10.1818H17.4545V4.84847C17.4545 4.04517 16.8033 3.39392 16 3.39392C15.1967 3.39392 14.5455 4.04517 " +
        "14.5455 4.84847V10.1818H9.21212C4.13256 10.1818 0 14.3144 0 19.3939C0 24.4735 4.13256 28.606 9.21212 28.606" +
        "C11.266 28.606 13.2518 27.921 14.8639 26.6666H17.1362C18.7482 27.921 20.734 28.606 22.788 28.606" +
        "C27.8675 28.606 32.0001 24.4735 32.0001 19.3939C32.0001 14.3144 27.8674 10.1818 22.7879 10.1818z" +
        "M22.7879 25.697C21.2527 25.697 19.7732 25.1374 18.6221 24.1215C18.3563 23.887 18.0141 23.7576 17.6596 23.7576" +
        "H14.3405C13.986 23.7576 13.6437 23.887 13.378 24.1215C12.2268 25.1374 10.7473 25.697 9.21212 25.697" +
        "C5.73663 25.697 2.90909 22.8694 2.90909 19.3939C2.90909 15.9184 5.73663 13.0909 9.21212 13.0909H22.7879" +
        "C26.2634 13.0909 29.0909 15.9184 29.0909 19.3939C29.0909 22.8694 26.2634 25.697 22.7879 25.697z",
)

private val GamepadDpad = VectorShape(
    "M11.1515 17.9394H10.6667V17.4545C10.6667 16.6512 10.0154 16 9.21212 16C8.40882 16 7.75757 16.6512 7.75757 17.4545" +
        "V17.9394H7.27272C6.46942 17.9394 5.81818 18.5906 5.81818 19.3939C5.81818 20.1972 6.46942 20.8485 7.27272 20.8485" +
        "H7.75757V21.3333C7.75757 22.1366 8.40882 22.7879 9.21212 22.7879C10.0154 22.7879 10.6667 22.1366 10.6667 21.3333" +
        "V20.8485H11.1515C11.9548 20.8485 12.6061 20.1972 12.6061 19.3939C12.6061 18.5906 11.9548 17.9394 11.1515 17.9394z",
)

private val GamepadAction = VectorShape(
    "M23.1307 16.9941L20.3948 19.73C20.3925 19.7322 20.39 19.7341 20.3879 19.7362C20.3533 19.7708 20.321 19.8071 " +
        "20.2903 19.8449C19.8438 20.3897 19.854 21.1823 20.3186 21.7171C20.3411 21.7432 20.3634 21.7695 20.3879 21.7939" +
        "C20.422 21.8281 20.4579 21.8604 20.4951 21.8907C20.7623 22.1101 21.0893 22.2199 21.4164 22.2199" +
        "C21.7432 22.2199 22.0698 22.1104 22.3369 21.8915C22.3746 21.8609 22.4109 21.8285 22.4455 21.7939" +
        "C22.4476 21.7917 22.4494 21.7894 22.4516 21.7873L25.1877 19.0512C25.7557 18.4832 25.7557 17.5622 25.1877 16.9941" +
        "C24.6197 16.4262 23.6987 16.4262 23.1307 16.9941z",
)

private val EmojiFace = VectorShape(
    "M16,2C8.3,2,2,8.3,2,16s6.3,14,14,14s14-6.3,14-14S23.7,2,16,2z " +
        "M20,11c1.7,0,3,1.3,3,3c0,0.6-0.4,1-1,1s-1-0.4-1-1 c0-0.6-0.4-1-1-1s-1,0.4-1,1c0,0.6-0.4,1-1,1s-1-0.4-1-1" +
        "C17,12.3,18.3,11,20,11z " +
        "M12,11c1.7,0,3,1.3,3,3c0,0.6-0.4,1-1,1s-1-0.4-1-1 c0-0.6-0.4-1-1-1s-1,0.4-1,1c0,0.6-0.4,1-1,1s-1-0.4-1-1" +
        "C9,12.3,10.3,11,12,11z " +
        "M16,25c-4.4,0-8-3.6-8-8c0-0.1,0-0.2,0-0.3 c0-0.3,0.2-0.7,0.5-0.9c0.3-0.2,0.6-0.3,0.9-0.1" +
        "c1.9,0.8,4.2,1.2,6.6,1.2s4.7-0.4,6.6-1.2c0.3-0.1,0.6-0.1,0.9,0.1 c0.3,0.2,0.4,0.5,0.5,0.8c0,0.2,0,0.3,0,0.4" +
        "C24,21.4,20.4,25,16,25z",
)

private val GearBody = VectorShape(
    "M19.1772 0.674927C20.7358 0.674927 22.0751 1.74814 22.3683 3.23238L22.4986 3.89238" +
        "C23.0112 6.48658 25.7789 8.03578 28.3524 7.16905L29.0075 6.94845C30.4799 6.45258 32.1081 7.04032 32.8874 8.34903" +
        "L34.0645 10.3257C34.8439 11.6345 34.5548 13.2954 33.3756 14.2837L32.8512 14.7233" +
        "C30.7901 16.4508 30.7901 19.5492 32.8512 21.2766L33.3756 21.7161C34.5548 22.7044 34.8439 24.3654 34.0645 25.6741" +
        "L32.8875 27.6508C32.1081 28.9596 30.4798 29.5473 29.0073 29.0514L28.3525 28.8307" +
        "C25.7788 27.9639 23.0112 29.5131 22.4986 32.1075L22.3683 32.7675C22.0751 34.2517 20.7358 35.325 19.1772 35.325" +
        "H16.8228C15.2642 35.325 13.925 34.2517 13.6317 32.7676L13.5012 32.1072" +
        "C12.9886 29.5131 10.2209 27.9639 7.64733 28.8307L6.99268 29.0512C5.52024 29.5473 3.89197 28.9594 3.11257 27.6507" +
        "L1.93545 25.6741C1.15608 24.3654 1.44517 22.7044 2.62434 21.7161L3.14883 21.2766" +
        "C5.20986 19.549 5.20986 16.4508 3.14883 14.7234L2.62434 14.2838C1.44517 13.2954 1.15608 11.6345 1.93545 10.3258" +
        "L3.11262 8.34907C3.89199 7.04034 5.52021 6.45259 6.99264 6.94849L7.64746 7.16904" +
        "C10.221 8.03578 12.9886 6.48669 13.5012 3.89254L13.6317 3.23226C13.925 1.74808 15.264 0.674927 16.8228 0.674927" +
        "H19.1772Z" +
        "M18 22.95C20.7337 22.95 22.95 20.7337 22.95 18C22.95 15.2661 20.7337 13.0499 18 13.0499" +
        "C15.2661 13.0499 13.05 15.2661 13.05 18C13.05 20.7337 15.2661 22.95 18 22.95Z",
)

private val PenBody = VectorShape(
    "M20.4421 6.55633L29.4435 15.5577L9.89734 35.1039L1.87187 35.9898" +
        "C0.797498 36.1087 -0.110236 35.2002 0.00929512 34.1259L0.902264 26.0948L20.4421 6.55633Z" +
        "M35.0109 5.21617L30.7844 0.989685C29.466 -0.328674 27.3278 -0.328674 26.0095 0.989685" +
        "L22.0333 4.96586L31.0347 13.9673L35.0109 9.99109C36.3292 8.67203 36.3292 6.53453 35.0109 5.21617Z",
)

private val PersonHead = VectorShape(
    "M12 2A4 4 0 1 0 12 10A4 4 0 1 0 12 2Z",
    PathFillType.EvenOdd,
)

private val PersonBody = VectorShape(
    "M12 11a6 6 0 0 1 6 6v1H6v-1a6 6 0 0 1 6-6z",
    PathFillType.EvenOdd,
)

private val DiamondBody = VectorShape(
    "M15.9575 3H8.04251H8.04245C7.56651 2.99998 7.14462 2.99996 6.78932 3.0324" +
        "C6.4039 3.0676 6.02795 3.14535 5.65587 3.33907C5.2838 3.53279 5.00451 3.7962 4.75466 4.09176" +
        "C4.52432 4.36424 4.28239 4.70989 4.00946 5.09982L3.98646 5.13269L3.38928 5.9858L3.35846 6.02983" +
        "C2.97332 6.57997 2.63623 7.06146 2.40507 7.48985C2.15531 7.9527 1.97719 8.44362 1.99402 9.01492" +
        "C2.01085 9.58621 2.21757 10.0658 2.49415 10.5131C2.75014 10.9272 3.11499 11.388 3.53186 11.9145" +
        "L8.86406 18.6499L8.86416 18.65C9.21107 19.0883 9.50591 19.4607 9.7686 19.7453" +
        "C10.0411 20.0406 10.3437 20.3151 10.7291 20.4954C11.5345 20.872 12.4655 20.872 13.2709 20.4954" +
        "C13.6563 20.3151 13.9589 20.0406 14.2314 19.7453C14.4941 19.4607 14.789 19.0882 15.1359 18.6499" +
        "L20.4681 11.9145L20.4682 11.9145C20.885 11.388 21.2499 10.9272 21.5058 10.5131" +
        "C21.7824 10.0658 21.9891 9.58621 22.006 9.01492C22.0228 8.44362 21.8447 7.9527 21.5949 7.48985" +
        "C21.3638 7.06146 21.0267 6.57997 20.6415 6.02983L19.9905 5.09985C19.7176 4.7099 19.4757 4.36424 " +
        "19.2453 4.09176C18.9955 3.7962 18.7162 3.53279 18.3441 3.33907C17.972 3.14535 17.5961 3.0676 " +
        "17.2107 3.0324C16.8554 2.99996 16.4335 2.99998 15.9575 3Z" +
        "M9.83205 8.0547C10.1384 7.59517 10.0142 6.9743 9.5547 6.66795C9.09517 6.3616 8.4743 6.48577 8.16795 6.9453" +
        "L7.66795 7.6953C7.12573 8.50863 7.18306 9.58172 7.80884 10.3327L9.73178 12.6402" +
        "C10.0853 13.0645 10.7159 13.1218 11.1402 12.7682C11.5645 12.4147 11.6218 11.7841 11.2682 11.3598" +
        "L9.34528 9.05229C9.28653 8.98179 9.28115 8.88105 9.33205 8.8047L9.83205 8.0547Z",
    PathFillType.EvenOdd,
)

private val DoorOutArrow = VectorShape(
    "M17.2929 14.2929C16.9024 14.6834 16.9024 15.3166 17.2929 15.7071C17.6834 16.0976 18.3166 16.0976 18.7071 15.7071" +
        "L21.6201 12.7941C21.6351 12.7791 21.6497 12.7637 21.6637 12.748C21.87 12.5648 22 12.2976 22 12" +
        "C22 11.7024 21.87 11.4352 21.6637 11.252C21.6497 11.2363 21.6351 11.2209 21.6201 11.2059L18.7071 8.29289" +
        "C18.3166 7.90237 17.6834 7.90237 17.2929 8.29289C16.9024 8.68342 16.9024 9.31658 17.2929 9.70711" +
        "L18.5858 11H13C12.4477 11 12 11.4477 12 12C12 12.5523 12.4477 13 13 13H18.5858L17.2929 14.2929Z",
)

private val DoorOutDoor = VectorShape(
    "M5 2C3.34315 2 2 3.34315 2 5V19C2 20.6569 3.34315 22 5 22H14.5C15.8807 22 17 20.8807 17 19.5V16.7326" +
        "C16.8519 16.647 16.7125 16.5409 16.5858 16.4142C15.9314 15.7598 15.8253 14.7649 16.2674 14H13" +
        "C11.8954 14 11 13.1046 11 12C11 10.8954 11.8954 10 13 10H16.2674C15.8253 9.23514 15.9314 8.24015 " +
        "16.5858 7.58579C16.7125 7.4591 16.8519 7.35296 17 7.26738V4.5C17 3.11929 15.8807 2 14.5 2H5Z",
)

private val TrashbinLid = VectorShape(
    "M3 6H21",
    strokeWidth = 2f,
)

private val TrashbinLidStroke = VectorShape(
    "M19 6V20C19 21.1046 18.1046 22 17 22H7C5.89543 22 5 21.1046 5 20V6",
    strokeWidth = 2f,
)

private val TrashbinHandle = VectorShape(
    "M8 6V4C8 2.89543 8.89543 2 10 2H14C15.1046 2 16 2.89543 16 4V6",
    strokeWidth = 2f,
)

private val TrashbinBarLeft = VectorShape(
    "M10 11V17",
    strokeWidth = 2f,
)

private val TrashbinBarRight = VectorShape(
    "M14 11V17",
    strokeWidth = 2f,
)


private const val CrossBody = "M487.148,1053.48 L492.813,1047.82 C494.376,1046.26 494.376,1043.72 492.813,1042.16" +
    " C491.248,1040.59 488.712,1040.59 487.148,1042.16 L481.484,1047.82 L475.82,1042.16" +
    " C474.257,1040.59 471.721,1040.59 470.156,1042.16 C468.593,1043.72 468.593,1046.26 470.156,1047.82" +
    " L475.82,1053.48 L470.156,1059.15 C468.593,1060.71 468.593,1063.25 470.156,1064.81" +
    " C471.721,1066.38 474.257,1066.38 475.82,1064.81 L481.484,1059.15 L487.148,1064.81" +
    " C488.712,1066.38 491.248,1066.38 492.813,1064.81 C494.376,1063.25 494.376,1060.71 492.813,1059.15" +
    " L487.148,1053.48"

private val PeopleHead = VectorShape(
    "M9.66667 10.3333C9.66667 12.013 10.3339 13.6239 11.5217 14.8117C12.7094 15.9994 14.3203 16.6667 16 16.6667" +
        "C17.6797 16.6667 19.2906 15.9994 20.4783 14.8117C21.6661 13.6239 22.3333 12.013 22.3333 10.3333" +
        "C22.3333 8.65363 21.6661 7.04272 20.4783 5.85499C19.2906 4.66726 17.6797 4 16 4" +
        "C14.3203 4 12.7094 4.66726 11.5217 5.85499C10.3339 7.04272 9.66667 8.65363 9.66667 10.3333Z",
)

private val PeopleBody = VectorShape(
    "M26 27.3333C26 24.6811 24.9464 22.1376 23.0711 20.2622C21.1957 18.3869 18.6522 17.3333 16 17.3333" +
        "C13.3478 17.3333 10.8043 18.3869 8.92893 20.2622C7.05357 22.1376 6 24.6811 6 27.3333" +
        "C6 27.5101 6.07024 27.6797 6.19526 27.8047C6.32029 27.9297 6.48986 28 6.66667 28H25.3333" +
        "C25.5101 28 25.6797 27.9297 25.8047 27.8047C25.9298 27.6797 26 27.5101 26 27.3333Z",
)

private const val JoystickBody =
    "M32.979 11.9001C32.9756 11.8511 32.9716 11.8022 32.967 11.7534C32.834 9.65204 31.9901 7.68449 30.6049 6.24618" +
        "C29.2197 4.80788 27.3959 4.00542 25.5 4.00008H10.5C8.5775 3.99043 6.72597 4.80637 5.33205 6.27752" +
        "C3.93813 7.74867 3.10961 9.76128 3.0195 11.8951C3.0045 12.0267 3 12.1634 3 12.3167V23.1667" +
        "C3 24.7083 3.5595 26.2133 4.533 27.2933C5.52121 28.3842 6.85701 28.9975 8.25 29C10.95 29 12.006 27.3333 13.5 24" +
        "C13.719 23.5134 14.988 20.6667 18 20.6667C20.994 20.6667 22.2795 23.5117 22.5 24C24.006 27.3333 25.05 29 27.75 29" +
        "C29.1375 29 30.492 28.3783 31.464 27.2967C32.4458 26.1987 32.9978 24.7144 33 23.1667V12.3334" +
        "C33 12.1751 32.994 12.0334 32.979 11.9001ZM10.5 15.7184C10.1005 15.7284 9.7032 15.6497 9.33146 15.4868" +
        "C8.95972 15.3239 8.62102 15.0801 8.33524 14.7697C8.04946 14.4594 7.82237 14.0887 7.66729 13.6795" +
        "C7.51221 13.2703 7.43228 12.8308 7.43218 12.3867C7.43208 11.9427 7.51181 11.5032 7.66671 11.0939" +
        "C7.8216 10.6846 8.04853 10.3138 8.33417 10.0033C8.61981 9.69276 8.9584 9.44878 9.33007 9.28567" +
        "C9.70174 9.12255 10.099 9.04358 10.4985 9.0534C11.2823 9.07266 12.0283 9.43211 12.5766 10.0548" +
        "C13.1249 10.6775 13.432 11.5139 13.4322 12.3851C13.4324 13.2562 13.1256 14.0928 12.5776 14.7158" +
        "C12.0296 15.3388 11.2838 15.6987 10.5 15.7184ZM25.5 7.38507C25.8978 7.38507 26.2794 7.56067 26.5607 7.87323" +
        "C26.842 8.18579 27 8.60971 27 9.05173C27 9.49376 26.842 9.91768 26.5607 10.2302C26.2794 10.5428 25.8978 10.7184 25.5 10.7184" +
        "C25.1022 10.7184 24.7206 10.5428 24.4393 10.2302C24.158 9.91768 24 9.49376 24 9.05173" +
        "C24 8.60971 24.158 8.18579 24.4393 7.87323C24.7206 7.56067 25.1022 7.38507 25.5 7.38507ZM22.5 14.0517" +
        "C22.1022 14.0517 21.7206 13.8761 21.4393 13.5636C21.158 13.251 21 12.8271 21 12.3851C21 11.943 21.158 11.5191" +
        "21.4393 11.2065C21.7206 10.894 22.1022 10.7184 22.5 10.7184C22.8978 10.7184 23.2794 10.894 23.5607 11.2065" +
        "C23.842 11.5191 24 11.943 24 12.3851C24 12.8271 23.842 13.251 23.5607 13.5636C23.2794 13.8761 22.8978 14.0517 22.5 14.0517Z" +
        "M25.5 17.385C25.1022 17.385 24.7206 17.2094 24.4393 16.8969C24.158 16.5843 24 16.1604 24 15.7184" +
        "C24 15.2764 24.158 14.8524 24.4393 14.5399C24.7206 14.2273 25.1022 14.0517 25.5 14.0517" +
        "C25.8978 14.0517 26.2794 14.2273 26.5607 14.5399C26.842 14.8524 27 15.2764 27 15.7184" +
        "C27 16.1604 26.842 16.5843 26.5607 16.8969C26.2794 17.2094 25.8978 17.385 25.5 17.385ZM28.5 14.0517" +
        "C28.1022 14.0517 27.7206 13.8761 27.4393 13.5636C27.158 13.251 27 12.8271 27 12.3851C27 11.943 27.158 11.5191" +
        "27.4393 11.2065C27.7206 10.894 28.1022 10.7184 28.5 10.7184C28.8978 10.7184 29.2794 10.894 29.5607 11.2065" +
        "C29.842 11.5191 30 11.943 30 12.3851C30 12.8271 29.842 13.251 29.5607 13.5636C29.2794 13.8761 28.8978 14.0517 28.5 14.0517Z"

private val HeartBody = VectorShape(
    "M1.24264 8.24264L8 15L14.7574 8.24264C15.553 7.44699 16 6.36786 16 5.24264V5.05234" +
        "C16 2.8143 14.1857 1 11.9477 1C10.7166 1 9.55233 1.55959 8.78331 2.52086L8 3.5" +
        "L7.21669 2.52086C6.44767 1.55959 5.28338 1 4.05234 1C1.8143 1 0 2.8143 0 5.05234V5.24264" +
        "C0 6.36786 0.44699 7.44699 1.24264 8.24264Z",
)

private val RepostBody = VectorShape(
    "M5 4a2 2 0 0 0-2 2v6H0l4 4 4-4H5V6h7l2-2H5zm10 4h-3l4-4 4 4h-3v6a2 2 0 0 1-2 2H6l2-2h7V8z",
)

private val ShareBody = VectorShape(
    "M0 25.472q0 2.368 1.664 4.032t4.032 1.664h18.944q2.336 0 4-1.664t1.664-4.032v-8.192l-3.776 3.168v5.024" +
        "q0 0.8-0.544 1.344t-1.344 0.576h-18.944q-0.8 0-1.344-0.576t-0.544-1.344v-18.944" +
        "q0-0.768 0.544-1.344t1.344-0.544h9.472v-3.776h-9.472q-2.368 0-4.032 1.664t-1.664 4v18.944z" +
        "M5.696 19.808q0 2.752 1.088 5.28 0.512-2.944 2.24-5.344t4.288-3.872 5.632-1.664v5.6l11.36-9.472" +
        "-11.36-9.472v5.664q-2.688 0-5.152 1.056t-4.224 2.848-2.848 4.224-1.024 5.152z" +
        "M32 22.080v0 0 0z",
)

private val FlagBody = VectorShape(
    "M5.75 1C6.16421 1 6.5 1.33579 6.5 1.75V3.6L8.22067 3.25587C9.8712 2.92576 11.5821 3.08284 13.1449 3.70797" +
        "L13.3486 3.78943C14.9097 4.41389 16.628 4.53051 18.2592 4.1227C19.0165 3.93339 19.75 4.50613 19.75 5.28669" +
        "V12.6537C19.75 13.298 19.3115 13.8596 18.6864 14.0159L18.472 14.0695C16.7024 14.5119 14.8385 14.3854 " +
        "13.1449 13.708C11.5821 13.0828 9.8712 12.9258 8.22067 13.2559L6.5 13.6V21.75C6.5 22.1642 6.16421 22.5 " +
        "5.75 22.5C5.33579 22.5 5 22.1642 5 21.75V1.75C5 1.33579 5.33579 1 5.75 1Z",
)

private val PinBody = VectorShape(
    "M19.1835 7.80516L16.2188 4.83755C14.1921 2.8089 13.1788 1.79457 12.0904 2.03468" +
        "C11.0021 2.2748 10.5086 3.62155 9.5217 6.31506L8.85373 8.1381" +
        "C8.59063 8.85617 8.45908 9.2152 8.22239 9.49292C8.11619 9.61754 7.99536 9.72887 7.86251 9.82451" +
        "C7.56644 10.0377 7.19811 10.1392 6.46145 10.3423C4.80107 10.8 3.97088 11.0289 3.65804 11.5721" +
        "C3.5228 11.8069 3.45242 12.0735 3.45413 12.3446C3.45809 12.9715 4.06698 13.581 5.28476 14.8" +
        "L6.69935 16.2163L2.22345 20.6964C1.92552 20.9946 1.92552 21.4782 2.22345 21.7764" +
        "C2.52138 22.0746 3.00443 22.0746 3.30236 21.7764L7.77841 17.2961L9.24441 18.7635" +
        "C10.4699 19.9902 11.0827 20.6036 11.7134 20.6045C11.9792 20.6049 12.2404 20.5358 12.4713 20.4041" +
        "C13.0192 20.0914 13.2493 19.2551 13.7095 17.5825C13.9119 16.8472 14.013 16.4795 14.2254 16.1835" +
        "C14.3184 16.054 14.4262 15.9358 14.5468 15.8314C14.8221 15.593 15.1788 15.459 15.8922 15.191" +
        "L17.7362 14.4981C20.4 13.4973 21.7319 12.9969 21.9667 11.9115C22.2014 10.826 21.1954 9.81905 " +
        "19.1835 7.80516Z",
)

private val CalendarHeader = VectorShape(
    "M15.5 5C15.5 4.17158 14.8285 3.5 14 3.5C13.1716 3.5 12.5 4.17158 12.5 5V8.15852" +
        "C9.62139 8.38902 7.73159 8.95474 6.34319 10.3431C4.95479 11.7315 4.38907 13.6213 4.15857 16.5" +
        "H43.8414C43.611 13.6213 43.0452 11.7315 41.6568 10.3431C40.2684 8.95474 38.3786 8.38902 35.5 8.15852" +
        "V5C35.5 4.17158 34.8284 3.5 34 3.5C33.1716 3.5 32.5 4.17158 32.5 5V8.0258C31.1694 8 29.678 8 28 8H20" +
        "C18.322 8 16.8306 8 15.5 8.0258V5Z",
)

private val CalendarBody = VectorShape(
    "M44 24V28C44 35.5424 44 39.3138 41.6568 41.6568C39.3138 44 35.5424 44 28 44H20" +
        "C12.4575 44 8.6863 44 6.34314 41.6568C4 39.3138 4 35.5424 4 28V24C4 22.322 4 20.8306 4.0258 19.5" +
        "H43.9742C44 20.8306 44 22.322 44 24ZM33 36C34.6568 36 36 34.6568 36 33C36 31.3432 34.6568 30 33 30" +
        "C31.3432 30 30 31.3432 30 33C30 34.6568 31.3432 36 33 36Z",
    PathFillType.EvenOdd,
)

private val PhoneBody = VectorShape(
    "M9.5 21.25H9.51417M8.08333 4.25H10.9167M5.53333 25.5H13.4667C15.0535 25.5 15.847 25.5 16.453 25.1912" +
        "C16.9861 24.9196 17.4196 24.4861 17.6912 23.953C18 23.347 18 22.5535 18 20.9667V4.53333" +
        "C18 2.94652 18 2.15311 17.6912 1.54703C17.4196 1.01389 16.9861 0.580451 16.453 0.308819" +
        "C15.847 -1.0555e-07 15.0535 0 13.4667 0H5.53333C3.94652 0 3.15311 -1.0555e-07 2.54703 0.308819" +
        "C2.01389 0.580451 1.58045 1.01389 1.30882 1.54703C1 2.15311 1 2.94651 1 4.53333V20.9667" +
        "C1 22.5535 1 23.347 1.30882 23.953C1.58045 24.4861 2.01389 24.9196 2.54703 25.1912" +
        "C3.15311 25.5 3.94651 25.5 5.53333 25.5Z",
    strokeWidth = 2f,
)

private val BlockBody = VectorShape(
    "M500 930q-117 0-217-59-97-57-154-154-59-100-59-217t59-217q57-97 154-154 100-59 217-59" +
        "t217 59q97 57 154 154 59 100 59 217t-59 217q-57 97-154 154-100 59-217 59z" +
        "M320 760q39 28 85.5 42.5T500 817q86 0 160-44 71-42 113-113 44-74 44-160 0-48-14.5-94.5T760 320z" +
        "m180-577q-86 0-160 44-71 42-113 113-44 74-44 160 0 48 14.5 94.5T240 680l440-440" +
        "q-39-28-85.5-42.5T500 183z",
    PathFillType.EvenOdd,
)

private val LockBody = VectorShape(
    "M7 10V7a5 5 0 0 1 10 0v3h1a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2v-7" +
        "a2 2 0 0 1 2-2h1zm2 0h6V7a3 3 0 0 0-6 0v3z",
    PathFillType.EvenOdd,
)

private val ArrowRightBody = VectorShape(
    "M7.9395 2.45401C7.65829 2.7353 7.50032 3.11676 7.50032 3.51451C7.50032 3.91226 7.65829 4.29372 7.9395 4.57501" +
        "L15.3645 12L7.9395 19.425C7.66626 19.7079 7.51507 20.0868 7.51849 20.4801C7.52191 20.8734 7.67966 21.2496" +
        " 7.95777 21.5277C8.23588 21.8059 8.6121 21.9636 9.0054 21.967C9.39869 21.9704 9.7776 21.8192 10.0605 21.546" +
        "L18.546 13.0605C18.8272 12.7792 18.9852 12.3978 18.9852 12C18.9852 11.6023 18.8272 11.2208 18.546 10.9395" +
        "L10.0605 2.45401C9.77921 2.1728 9.39775 2.01483 9 2.01483C8.60225 2.01483 8.22079 2.1728 7.9395 2.45401Z",
)

private val MoreTopDot = VectorShape(
    "M10 2C10 0.89543 9.10457 0 8 0C6.89543 0 6 0.895431 6 2C6 3.10457 6.89543 4 8 4" +
        "C9.10457 4 10 3.10457 10 2Z",
)

private val MoreMiddleDot = VectorShape(
    "M8 6C9.10457 6 10 6.89543 10 8C10 9.10457 9.10457 10 8 10C6.89543 10 6 9.10457 6 8" +
        "C6 6.89543 6.89543 6 8 6Z",
)

private val MoreBottomDot = VectorShape(
    "M8 12C9.10457 12 10 12.8954 10 14C10 15.1046 9.10457 16 8 16C6.89543 16 6 15.1046 6 14" +
        "C6 12.8954 6.89543 12 8 12Z",
)

private val WrenchShape = VectorShape(
    "M60 16c-2.211 0-4 1.789-4 4c0 6.625-5.371 12-12 12s-12-5.375-12-12S37.371 8 44 8" +
        "c2.211 0 4-1.789 4-4s-1.789-4-4-4C32.953 0 24 8.953 24 20c0 0.945 0.152 1.844 0.277 2.754" +
        "L3.516 43.516c-4.688 4.688-4.688 12.289 0 16.969c4.68 4.688 12.281 4.688 16.969 0" +
        "l20.762-20.762C42.156 39.848 43.055 40 44 40c11.047 0 20-8.953 20-20C64 17.789 62.211 16 60 16z",
)

private val PencilShape = VectorShape(
    "M20.4421 6.55633L29.4435 15.5577L9.89734 35.1039L1.87187 35.9898" +
        "C0.797498 36.1087-0.110236 35.2002 0.00929512 34.1259L0.902264 26.0948L20.4421 6.55633Z" +
        "M35.0109 5.21617L30.7844 0.989685C29.466-0.328674 27.3278-0.328674 26.0095 0.989685" +
        "L22.0333 4.96586L31.0347 13.9673L35.0109 9.99109C36.3292 8.67203 36.3292 6.53453 35.0109 5.21617Z",
)

private val UserAddHead = VectorShape(
    "M10 3C7.23858 3 5 5.23858 5 8C5 10.7614 7.23858 13 10 13" +
        "C12.7614 13 15 10.7614 15 8C15 5.23858 12.7614 3 10 3Z",
)

private val UserAddPlusVertical = VectorShape(
    "M19 10L19 16",
    strokeWidth = 2f,
)

private val UserAddPlusHorizontal = VectorShape(
    "M22 13L16 13",
    strokeWidth = 2f,
)

private val UserAddBody = VectorShape(
    "M17.1421 20.3825C17.6038 20.278 17.8806 19.7981 17.676 19.3713" +
        "C17.1242 18.2203 16.2173 17.2088 15.0419 16.4465" +
        "C13.5955 15.5085 11.8232 15 10 15C8.17681 15 6.40455 15.5085 4.95811 16.4465" +
        "C3.78266 17.2088 2.87577 18.2202 2.32396 19.3713C2.11935 19.7981 2.39623 20.278 2.85786 20.3825" +
        "C7.55976 21.4474 12.4402 21.4474 17.1421 20.3825Z",
)

private val GroupAddShape = VectorShape(
    "M17.5 12C20.5375661 12 23 14.4624339 23 17.5C23 20.5375661 20.5375661 23 17.5 23" +
        "C14.4624339 23 12 20.5375661 12 17.5C12 14.4624339 14.4624339 12 17.5 12Z" +
        "M17.5 13.9992349L17.4101244 14.0072906C17.2060313 14.0443345 17.0450996 14.2052662 17.0080557 14.4093593" +
        "L17 14.4992349L16.9996498 16.9992349L14.4976498 17L14.4077742 17.0080557" +
        "C14.2036811 17.0450996 14.0427494 17.2060313 14.0057055 17.4101244L13.9976498 17.5L14.0057055 17.5898756" +
        "C14.0427494 17.7939687 14.2036811 17.9549004 14.4077742 17.9919443L14.4976498 18L17.0006498 17.9992349" +
        "L17.0011076 20.5034847L17.0091633 20.5933603C17.0462073 20.7974534 17.207139 20.9583851 17.411232 20.995429" +
        "L17.5011076 21.0034847L17.5909833 20.995429C17.7950763 20.9583851 17.956008 20.7974534 17.993052 20.5933603" +
        "L18.0011076 20.5034847L18.0006498 17.9992349L20.5045655 18L20.5944411 17.9919443" +
        "C20.7985342 17.9549004 20.9594659 17.7939687 20.9965098 17.5898756L21.0045655 17.5L20.9965098 17.4101244" +
        "C20.9594659 17.2060313 20.7985342 17.0450996 20.5944411 17.0080557L20.5045655 17L17.9996498 16.9992349" +
        "L18 14.4992349L17.9919443 14.4093593C17.9549004 14.2052662 17.7939687 14.0443345 17.5898756 14.0072906" +
        "L17.5 13.9992349Z" +
        "M12.02195 13.9997937C11.3750475 15.010137 11 16.21127 11 17.5C11 18.3838153 11.1763947 19.2264314 11.4958991 19.9945634" +
        "C8.94205586 19.8573327 7.5 18.7731072 7.5 16.75L7.5 15.75C7.5 14.7835017 8.28350169 14 9.25 14L12.02195 13.9997937Z" +
        "M8.12599558 9.0000851C8.04374524 9.3196794 8 9.65473108 8 10C8 11.1155313 8.45664565 12.1244073 9.19320511 12.8498962" +
        "L9.35525927 13.0009561L9.25 13C8.94865366 13 8.65862814 13.0484702 8.38729437 13.1380397" +
        "C7.52254738 13.4234998 6.84765465 14.1264102 6.60122004 15.0081669L6.5667905 15.0090369" +
        "C3.6578611 15.0090369 2 13.9192116 2 11.75L2 10.75C2 9.8318266 2.70711027 9.07880766 3.60647279 9.0058012" +
        "L3.75 9L8.12599558 9.0000851Z" +
        "M12 7C13.6568542 7 15 8.34314575 15 10C15 11.6568542 13.6568542 13 12 13C10.3431458 13 9 11.6568542 9 10" +
        "C9 8.34314575 10.3431458 7 12 7Z" +
        "M20.25 9C21.2164983 9 22 9.78350169 22 10.75L21.9989377 11.7120717C22.0185903 12.0809152 21.988724 12.4190637 21.9114947 12.7263897" +
        "C20.751839 11.6544204 19.2023435 11 17.5 11C16.9146982 11 16.3474651 11.077361 15.8079678 11.2224158" +
        "C15.9331115 10.8382591 16 10.4269409 16 10C16 9.65473108 15.9562548 9.3196794 15.8740044 9.0000851L20.25 9Z" +
        "M6.5 2C8.15685425 2 9.5 3.34314575 9.5 5C9.5 6.65685425 8.15685425 8 6.5 8C4.84314575 8 3.5 6.65685425 3.5 5" +
        "C3.5 3.34314575 4.84314575 2 6.5 2Z" +
        "M17.5 2C19.1568542 2 20.5 3.34314575 20.5 5C20.5 6.65685425 19.1568542 8 17.5 8" +
        "C15.8431458 8 14.5 6.65685425 14.5 5C14.5 3.34314575 15.8431458 2 17.5 2Z",
)

private const val GlobeBody =
    "M45.5906 0L41.625 0.178125L37.6875 0.684375L33.7969 1.55625L30.0094 2.75625L26.325 4.275L22.8 6.09375L19.4438 8.24063L16.2938 10.6594L13.3594 13.35L10.6781 16.2938L8.24063 19.4438L6.1125 22.7906L4.275 26.325L2.75625 29.9906L1.55625 33.8063L0.684375 37.6781L0.178125 41.6344L0 45.6L0.178125 49.5656L0.684375 53.5219L1.55625 57.3938L2.75625 61.1906L4.275 64.875L6.1125 68.4094L8.24063 71.7563L10.6781 74.9063L13.3594 77.85L16.2938 80.5406L19.4438 82.9594L22.8 85.0875L26.325 86.925L30.0094 88.4438L33.7969 89.6438L37.6875 90.5156L41.625 91.0219L45.5906 91.2L49.575 91.0219L53.5125 90.5156L57.4031 89.6438L61.1906 88.4438L64.875 86.925L68.4 85.0875L71.7563 82.9594L74.9063 80.5406L77.8406 77.85L80.5219 74.9063L82.9406 71.7563L85.0875 68.4094L86.925 64.875L88.4438 61.1906L89.6344 57.3938L90.4969 53.5219L91.0219 49.5656L91.2 45.6L91.0219 41.6344L90.4969 37.6781L89.6344 33.8063L88.4438 29.9906L86.925 26.325L85.0875 22.7906L82.9406 19.4438L80.5219 16.2938L77.8406 13.35L74.9063 10.6594L71.7563 8.24063L68.4 6.09375L64.875 4.275L61.1906 2.75625L57.4031 1.55625L53.5125 0.684375L49.575 0.178125L45.5906 0ZM53.6438 6.17813L56.9344 6.99375L60.1406 8.08125L63.2625 9.44063L66.2344 11.0625L69.0656 12.9188L71.7375 15.0094L74.2219 17.3156L76.4906 19.8281L78.5531 22.5375L72.2719 24.0281L65.9156 25.2094L64.425 21.7219L62.7 18.3281L60.75 15.0656L58.5844 11.9438L56.2219 8.98125L53.6438 6.17813ZM41.7188 7.39688L40.4438 13.7625L39.3844 20.1844L38.5688 26.6344L33.6844 26.2688L28.8375 25.725L23.9906 25.0031L25.8469 21.8813L27.9563 18.9469L30.3094 16.1813L32.8688 13.6406L35.6344 11.2969L38.5969 9.21563L41.7188 7.39688ZM47.2125 7.4625L49.9781 10.0969L52.5375 12.9281L54.8719 15.9563L56.9719 19.1625L58.8469 22.4906L60.4406 25.9594L54.9563 26.475L49.4531 26.7656L43.9406 26.8125L44.7938 20.3156L45.8813 13.8563L47.2125 7.4625ZM31.1063 8.0625L28.0688 10.7906L25.2656 13.7625L22.7438 16.9688L20.4656 20.3625L18.4969 23.9438L12.6469 22.5375L14.7094 19.8281L16.9969 17.3063L19.4719 15L22.1625 12.9L24.9938 11.025L27.9844 9.4125L31.1063 8.0625ZM9.75938 27.3094L16.3594 28.95L15.0938 32.925L14.175 36.975L13.6219 41.0906L13.4063 45.2344L9.4125 44.4188L5.42813 43.5188L5.74688 40.1438L6.3375 36.825L7.21875 33.5625L8.35313 30.375L9.75938 27.3094ZM81.4406 27.3094L82.8469 30.375L83.9813 33.5625L84.8625 36.825L85.4531 40.1438L85.7719 43.5188L80.4656 44.7L75.1031 45.7313L69.7219 46.575L69.6469 42.4781L69.2719 38.4L68.6063 34.35L67.6406 30.3656L72.2719 29.5125L76.875 28.4906L81.4406 27.3094ZM21.6656 30.0469L27.1125 30.9094L32.5781 31.5469L38.0719 31.9781L37.7531 37.3406L37.575 42.7219V48.0938L31.2844 47.6813L25.0125 47.0438L18.7875 46.1719L18.8719 42.8813L19.2 39.6L19.7813 36.3469L20.6156 33.15L21.6656 30.0469ZM62.2875 31.1438L63.2719 35.1L63.9656 39.1219L64.3125 43.1813L64.35 47.25L57.225 47.8875L50.0906 48.225L42.9375 48.2531V42.8906L43.1156 37.5375L43.4438 32.175L49.7344 32.1188L56.025 31.7906L62.2875 31.1438ZM5.52188 49.0406L9.58125 49.9406L13.6781 50.7563L14.1656 54.0656L14.85 57.3469L15.7781 60.5813L16.9125 63.7313L18.2719 66.8063L14.2406 65.8594L10.2375 64.7906L8.78438 61.8094L7.56563 58.7438L6.62813 55.575L5.93438 52.3406L5.52188 49.0406ZM85.6781 49.0406L85.2656 52.3406L84.5719 55.575L83.6344 58.7438L82.4156 61.8094L80.9625 64.7906L75.675 66.1875L70.35 67.3313L64.9688 68.2781L66.525 64.3594L67.7719 60.3281L68.7281 56.2125L69.375 52.05L74.8313 51.2156L80.2688 50.2125L85.6781 49.0406ZM19.2 51.6656L25.3688 52.4813L31.5281 53.0906L37.7344 53.475L38.0531 58.8563L38.5313 64.2281L39.1875 69.5719L34.4719 69.2531L29.7656 68.7563L25.0781 68.1L23.3813 65.0344L21.9375 61.8281L20.7563 58.5188L19.8469 55.125L19.2 51.6656ZM63.8813 52.7063L63.2719 56.1L62.4563 59.4656L61.4063 62.7375L60.1219 65.9625L58.65 69.0844L53.9813 69.4688L49.3031 69.6844L44.6156 69.7406L43.9406 64.3875L43.4438 59.0156L43.1156 53.6344L50.0438 53.5875L56.9719 53.2781L63.8813 52.7063ZM14.8313 71.5313L18.3375 72.3094L21.8625 72.9844L23.8969 75.7688L26.1188 78.3938L28.5375 80.8594L31.1063 83.1375L28.0219 81.8063L25.0594 80.2031L22.2469 78.3656L19.5844 76.3031L17.1094 74.0063L14.8313 71.5313ZM76.3688 71.5313L74.0906 74.0063L71.6156 76.3031L68.9531 78.3656L66.1406 80.1844L63.1781 81.7875L60.0938 83.1375L56.9063 84.225L53.6438 85.0219L55.9781 82.4906L58.1531 79.8188L60.1688 77.0156L61.9969 74.1094L66.8156 73.4156L71.6156 72.5531L76.3688 71.5313ZM29.5125 74.1375L34.7625 74.6625L40.0031 74.9906L40.8094 79.4156L41.7188 83.8031L38.3625 81.825L35.175 79.5281L32.2313 76.9594L29.5125 74.1375ZM55.2094 74.7656L52.7813 77.9625L50.1094 80.9719L47.2125 83.7375L46.2844 79.4344L45.4688 75.1125L50.3438 75.0188L55.2094 74.7656Z"

private val MonitorBody = VectorShape(
    "M3 4.5C3 3.67157 3.67157 3 4.5 3H19.5C20.3284 3 21 3.67157 21 4.5V15.5" +
        "C21 16.3284 20.3284 17 19.5 17H4.5C3.67157 17 3 16.3284 3 15.5V4.5Z" +
        "M9 21H15M12 17V21",
    strokeWidth = 1.8f,
)
