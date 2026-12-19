// © 2026 Craig. All rights reserved.
package com.example.i18n

import com.example.model.AppLanguage
import com.example.model.ItemKind

data class AppStrings(
    val appName: String,
    val tagline: String,
    val langEnglish: String,
    val langKiswahili: String,
    val parentConsentLabel: String,
    val continueWithGoogle: String,
    val signingIn: String,
    val enterWithNameOnly: String,
    val yourNameLabel: String,
    val yourNameHint: String,
    val enterButton: String,
    val privacyNote: String,
    val myPortfolioTitle: String,
    val savedOnlineLabel: String,
    val savedOnPhoneLabel: String,
    val searchPlaceholder: String,
    val filterAll: String,
    val noFoldersTitle: String,
    val noFoldersSubtitle: String,
    val noFolderFound: String,
    val noFolderFoundSubtitle: String,
    val createFolder: String,
    val createFolderTitle: String,
    val editFolderTitle: String,
    val projectTitleLabel: String,
    val projectTitleHint: String,
    val subjectLabel: String,
    val subjectHint: String,
    val descriptionLabel: String,
    val descriptionHint: String,
    val addFiles: String,
    val addMoreFiles: String,
    val filesPickerHint: String,
    val saveFolder: String,
    val save: String,
    val cancel: String,
    val edit: String,
    val delete: String,
    val remove: String,
    val filesHeading: String,
    val noFilesYet: String,
    val removeFileTitle: String,
    val removeFileMessage: String,
    val moveToTrashTitle: String,
    val moveToTrashMessage: String,
    val moveToTrashConfirm: String,
    val movedToTrashToast: String,
    val folderSavedToast: String,
    val folderUpdatedToast: String,
    val fileRemovedToast: String,
    val folderRestoredToast: String,
    val folderDeletedForeverToast: String,
    val menuTitle: String,
    val editName: String,
    val saveName: String,
    val nameUpdatedToast: String,
    val languageLabel: String,
    val linkGoogleAccount: String,
    val linkingGoogle: String,
    val linkedGoogleToast: String,
    val recentlyDeletedTitle: String,
    val recentlyDeletedEmpty: String,
    val recentlyDeletedHint: String,
    val restore: String,
    val deleteForever: String,
    val deleteForeverTitle: String,
    val deleteForeverMessage: String,
    val switchAccount: String,
    val generalSubject: String,
    val pictureLabel: String,
    val videoLabel: String,
    val documentLabel: String,
    val openFile: String,
    val savedOnOtherPhoneNote: String,
    val savingFolderBusy: String,
    val addingFilesBusy: String,
    val backLabel: String,
    val menuLabel: String,
    val clearSearchLabel: String,
    val closeViewerLabel: String,
    val openWithAnotherApp: String
) {
    fun fileCountText(count: Int): String = when {
        this === SwahiliStrings -> when (count) {
            0 -> "Faili"
            1 -> "Faili 1"
            else -> "Faili $count"
        }
        else -> when (count) {
            0 -> "Files"
            1 -> "1 file"
            else -> "$count files"
        }
    }

    fun daysLeftText(days: Int): String {
        val safeDays = days.coerceAtLeast(1)
        return if (this === SwahiliStrings) {
            if (safeDays == 1) "Siku 1 imebaki" else "Siku $safeDays zimebaki"
        } else {
            if (safeDays == 1) "1 day left" else "$safeDays days left"
        }
    }

    fun kindLabel(kind: ItemKind): String = when (kind) {
        ItemKind.PHOTO -> pictureLabel
        ItemKind.VIDEO -> videoLabel
        else -> documentLabel
    }

    fun filesReadyText(count: Int): String = if (this === SwahiliStrings) {
        if (count == 1) "Faili 1 tayari" else "Faili $count tayari"
    } else {
        if (count == 1) "1 file ready" else "$count files ready"
    }

    fun filesAddedToast(added: Int, failed: Int): String = if (this === SwahiliStrings) {
        when {
            failed > 0 && added > 0 -> "Imeongeza faili $added; $failed imeshindikana"
            failed > 0 -> "Imeshindwa kuongeza faili"
            added == 1 -> "Faili 1 imeongezwa"
            else -> "Faili $added zimeongezwa"
        }
    } else {
        when {
            failed > 0 && added > 0 -> "Added $added file(s); $failed failed"
            failed > 0 -> "Could not add selected file(s)"
            added == 1 -> "1 file added"
            else -> "$added files added"
        }
    }
}

val EnglishStrings = AppStrings(
    appName = "Tunza Mradi",
    tagline = "Your school projects, kept safe",
    langEnglish = "English",
    langKiswahili = "Kiswahili",
    parentConsentLabel = "My parent or guardian has said it is okay for me to use this app.",
    continueWithGoogle = "Continue with Google",
    signingIn = "Signing in…",
    enterWithNameOnly = "Enter with name only",
    yourNameLabel = "Your name",
    yourNameHint = "Enter your name",
    enterButton = "Enter",
    privacyNote = "We keep only your name and email so your folders stay safe with you.",
    myPortfolioTitle = "My Portfolio",
    savedOnlineLabel = "Saved online",
    savedOnPhoneLabel = "Saved on this phone",
    searchPlaceholder = "Search my folders",
    filterAll = "All",
    noFoldersTitle = "No folders yet",
    noFoldersSubtitle = "Tap Create Folder below to save your first school project.",
    noFolderFound = "No folder found",
    noFolderFoundSubtitle = "Try a different title or start a new folder.",
    createFolder = "Create Folder",
    createFolderTitle = "Create Folder",
    editFolderTitle = "Edit Folder",
    projectTitleLabel = "Project title",
    projectTitleHint = "e.g. Solar Water Heater",
    subjectLabel = "Subject",
    subjectHint = "e.g. Maths or Science",
    descriptionLabel = "Short description",
    descriptionHint = "What did you do in this project?",
    addFiles = "Add files",
    addMoreFiles = "Add more files",
    filesPickerHint = "Pick videos, pictures, or documents from your phone.",
    saveFolder = "Save Folder",
    save = "Save",
    cancel = "Cancel",
    edit = "Edit",
    delete = "Delete",
    remove = "Remove",
    filesHeading = "Files",
    noFilesYet = "No files in this folder yet. Tap Add files below.",
    removeFileTitle = "Remove this file?",
    removeFileMessage = "This file will be removed from this folder.",
    moveToTrashTitle = "Delete folder?",
    moveToTrashMessage = "It will move to Recently deleted. You can restore it for 30 days.",
    moveToTrashConfirm = "Move to Recently deleted",
    movedToTrashToast = "Moved to Recently deleted",
    folderSavedToast = "Folder saved",
    folderUpdatedToast = "Folder updated",
    fileRemovedToast = "File removed",
    folderRestoredToast = "Folder restored",
    folderDeletedForeverToast = "Folder deleted forever",
    menuTitle = "Menu",
    editName = "Edit name",
    saveName = "Save name",
    nameUpdatedToast = "Name updated",
    languageLabel = "Language",
    linkGoogleAccount = "Link Google account",
    linkingGoogle = "Linking Google…",
    linkedGoogleToast = "Work moved to your Google account",
    recentlyDeletedTitle = "Recently deleted",
    recentlyDeletedEmpty = "Recently deleted is empty.",
    recentlyDeletedHint = "Folders stay here for 30 days before they are erased for good.",
    restore = "Restore",
    deleteForever = "Delete forever",
    deleteForeverTitle = "Delete forever?",
    deleteForeverMessage = "This folder and its files will be erased permanently.",
    switchAccount = "Switch account",
    generalSubject = "General",
    pictureLabel = "Picture",
    videoLabel = "Video",
    documentLabel = "Document",
    openFile = "Open file",
    savedOnOtherPhoneNote = "Full file is stored on the phone where you added it.",
    savingFolderBusy = "Saving folder…",
    addingFilesBusy = "Adding files…",
    backLabel = "Back",
    menuLabel = "Open menu",
    clearSearchLabel = "Clear search",
    closeViewerLabel = "Close viewer",
    openWithAnotherApp = "Open with another app"
)

val SwahiliStrings = AppStrings(
    appName = "Tunza Mradi",
    tagline = "Miradi yako ya shule, mahali pamoja salama",
    langEnglish = "English",
    langKiswahili = "Kiswahili",
    parentConsentLabel = "Mzazi au mlezi wangu ameniruhusu kutumia programu hii.",
    continueWithGoogle = "Endelea na Google",
    signingIn = "Inaingia…",
    enterWithNameOnly = "Ingia kwa jina pekee",
    yourNameLabel = "Jina lako",
    yourNameHint = "Andika jina lako",
    enterButton = "Ingia",
    privacyNote = "Tunahifadhi jina na barua pepe yako pekee ili folda zako zibaki salama.",
    myPortfolioTitle = "Jalada Langu",
    savedOnlineLabel = "Imehifadhiwa mtandaoni",
    savedOnPhoneLabel = "Imehifadhiwa kwenye simu hii",
    searchPlaceholder = "Tafuta folda zangu",
    filterAll = "Zote",
    noFoldersTitle = "Bado hakuna folda",
    noFoldersSubtitle = "Bonyeza Unda Folda hapa chini kuhifadhi mradi wako wa kwanza.",
    noFolderFound = "Hakuna folda iliyopatikana",
    noFolderFoundSubtitle = "Jaribu jina lingine au unda folda mpya.",
    createFolder = "Unda Folda",
    createFolderTitle = "Unda Folda",
    editFolderTitle = "Hariri Folda",
    projectTitleLabel = "Kichwa cha mradi",
    projectTitleHint = "mf. Hita ya Jua",
    subjectLabel = "Somo",
    subjectHint = "mf. Hisabati au Sayansi",
    descriptionLabel = "Maelezo mafupi",
    descriptionHint = "Ulifanya nini kwenye mradi huu?",
    addFiles = "Ongeza faili",
    addMoreFiles = "Ongeza faili zaidi",
    filesPickerHint = "Chagua video, picha au hati kutoka kwenye simu yako.",
    saveFolder = "Hifadhi Folda",
    save = "Hifadhi",
    cancel = "Ghairi",
    edit = "Hariri",
    delete = "Futa",
    remove = "Ondoa",
    filesHeading = "Faili",
    noFilesYet = "Hakuna faili kwenye folda hii bado. Bonyeza Ongeza faili.",
    removeFileTitle = "Ondoa faili hii?",
    removeFileMessage = "Faili hii itaondolewa kwenye folda hii.",
    moveToTrashTitle = "Futa folda?",
    moveToTrashMessage = "Itahamishiwa kwenye Vilivyofutwa hivi karibuni. Unaweza kuirejesha ndani ya siku 30.",
    moveToTrashConfirm = "Hamisha kwenye Vilivyofutwa",
    movedToTrashToast = "Imehamishwa kwenye Vilivyofutwa",
    folderSavedToast = "Folda imehifadhiwa",
    folderUpdatedToast = "Folda imesasishwa",
    fileRemovedToast = "Faili imeondolewa",
    folderRestoredToast = "Folda imerejeshwa",
    folderDeletedForeverToast = "Folda imefutwa kabisa",
    menuTitle = "Menyu",
    editName = "Hariri jina",
    saveName = "Hifadhi jina",
    nameUpdatedToast = "Jina limesasishwa",
    languageLabel = "Lugha",
    linkGoogleAccount = "Unganisha akaunti ya Google",
    linkingGoogle = "Inaunganisha Google…",
    linkedGoogleToast = "Kazi zako zimehamishiwa kwenye Google",
    recentlyDeletedTitle = "Vilivyofutwa hivi karibuni",
    recentlyDeletedEmpty = "Hakuna folda iliyofutwa.",
    recentlyDeletedHint = "Folda hukaa hapa siku 30 kabla ya kufutwa kabisa.",
    restore = "Rejesha",
    deleteForever = "Futa kabisa",
    deleteForeverTitle = "Futa kabisa?",
    deleteForeverMessage = "Folda hii na faili zake zitafutwa kabisa milele.",
    switchAccount = "Badilisha akaunti",
    generalSubject = "Jumla",
    pictureLabel = "Picha",
    videoLabel = "Video",
    documentLabel = "Hati",
    openFile = "Fungua faili",
    savedOnOtherPhoneNote = "Faili kamili imehifadhiwa kwenye simu uliyoongezea.",
    savingFolderBusy = "Inahifadhi folda…",
    addingFilesBusy = "Inaongeza faili…",
    backLabel = "Rudi",
    menuLabel = "Fungua menyu",
    clearSearchLabel = "Futa utafutaji",
    closeViewerLabel = "Funga",
    openWithAnotherApp = "Fungua na programu nyingine"
)

fun stringsFor(language: AppLanguage): AppStrings =
    when (language) {
        AppLanguage.EN -> EnglishStrings
        AppLanguage.SW -> SwahiliStrings
    }
