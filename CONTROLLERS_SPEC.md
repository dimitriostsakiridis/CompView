# compview — Controllers Specification

Σύμβαση σύνδεσης FXML ↔ Java controllers για όλα τα views του `src/main/resources/fxml/`.
Το έγγραφο παράγεται **μόνο** από τα υπάρχοντα `.fxml` (καμία Java κλάση δεν έχει γραφτεί ακόμη).

---

## 0. Σύμβαση

| Θέμα | Κανόνας |
|---|---|
| Πακέτο controllers | `com.example.compview.controllers` |
| `fx:controller` | Δηλώνεται **μόνο** στο `MainLayout.fxml` σήμερα — τα υπόλοιπα 8 το προσθέτουν όταν γραφτούν |
| Πεδία | Ένα `@FXML` πεδίο ανά `fx:id`, ίδιο όνομα με το `fx:id`, ίδιος τύπος με τον πίνακα παρακάτω |
| Handlers | `onAction="#method"` → `@FXML private void method()` (ή `(ActionEvent event)` αν χρειάζεται το event) |
| `module-info.java` | Απαιτείται `opens com.example.compview.controllers to javafx.fxml;` (τα FXML φορτώνονται με reflection) |
| Δυναμικά views | Το `contentArea` (StackPane) γεμίζει με `FXMLLoader.load(...)` ενός view και `contentArea.getChildren().setAll(root)` |

> **Σημείωση:** τα 8 view-FXML δεν έχουν `fx:controller` και **κανένα** `onAction` — όλες οι ενέργειες
> θα συνδεθούν όταν γραφτούν οι controllers. Οι στήλες «προτεινόμενο `onAction`» είναι συμβόλαιο
> για το επόμενο βήμα, όχι υπάρχουσα δήλωση στο FXML.

## Επισκόπηση

| # | FXML | Controller | Root | fx:id | onAction στο FXML |
|---|---|---|---|---|---|
| 1 | `MainLayout.fxml` | `MainLayoutController` ✅ δηλωμένο | `BorderPane` | 22 | 8 |
| 2 | `Dashboard.fxml` | `DashboardController` | `ScrollPane` | 58 | 0 |
| 3 | `RoomInventory.fxml` | `RoomInventoryController` | `VBox` | 39 | 0 |
| 4 | `ComponentCatalog.fxml` | `ComponentCatalogController` | `VBox` | 53 | 0 |
| 5 | `RequestsMovements.fxml` | `RequestsMovementsController` | `VBox` | 54 | 0 |
| 6 | `CreateRequestMovement.fxml` | `CreateRequestMovementController` | `VBox` (modal) | 27 | 0 |
| 7 | `DynSearchReports.fxml` | `DynSearchReportsController` | `VBox` | 45 | 0 |
| 8 | `SystemAuditLog.fxml` | `SystemAuditLogController` | `VBox` | 29 | 0 |
| 9 | `SignIn.fxml` | `SignInController` | `StackPane` | 25 | 0 |

---

## 1. `MainLayout.fxml` → `MainLayoutController`

Δηλωμένο: `fx:controller="com.example.compview.controllers.MainLayoutController"` · Root: `BorderPane rootLayout`

### fx:id

| fx:id | Τύπος |
|---|---|
| `rootLayout` | `BorderPane` |
| `sidebar` | `VBox` |
| `pnlBrand` | `VBox` |
| `brandWordmark` | `Label` |
| `brandSubtitle` | `Label` |
| `navMenu` | `VBox` |
| `btnNavDashboard` | `Button` |
| `btnNavRoomInventory` | `Button` |
| `btnNavCatalog` | `Button` |
| `btnNavRequests` | `Button` |
| `btnNavSearch` | `Button` |
| `btnNavAuditLog` | `Button` |
| `pnlWorkspaceCard` | `VBox` |
| `workspaceTitle` | `Label` |
| `workspaceSubtitle` | `Label` |
| `btnHelp` | `Button` |
| `profileCard` | `VBox` |
| `userNameLabel` | `Label` |
| `userRoleBadge` | `Label` |
| `userRoomLabel` | `Label` |
| `logoutButton` | `Button` |
| `contentArea` | `StackPane` |

### onAction (πραγματικά στο FXML)

| Έλεγχος | Μέθοδος |
|---|---|
| `btnNavDashboard` | `#showDashboard` |
| `btnNavRoomInventory` | `#showRoomInventory` |
| `btnNavCatalog` | `#showComponentCatalog` |
| `btnNavRequests` | `#showRequestsMovements` |
| `btnNavSearch` | `#showDynamicSearch` |
| `btnNavAuditLog` | `#showSystemAuditLog` |
| `btnHelp` | `#showHelpDocumentation` |
| `logoutButton` | `#handleLogout` |

Πρόσθετο συμβόλαιο: το `btnNavDashboard` ξεκινά με `styleClass="nav-button, active"`· ο controller προσθέτει/αφαιρεί
την κλάση `active` ώστε να μένει ένα ενεργό nav item.

---

## 2. `Dashboard.fxml` → `DashboardController`

Δεν δηλώνεται controller · Root: `ScrollPane scrDashboard`

| fx:id | Τύπος |
|---|---|
| `scrDashboard` | `ScrollPane` |
| `containerDashboard` | `VBox` |
| `pnlPageHeader` | `HBox` |
| `lblPageTitle` | `Label` |
| `lblPageSubtitle` | `Label` |
| `cmbRoomFilter` | `ComboBox<String>` |
| `btnNewRequest` | `Button` |
| `pnlKpiRow` | `HBox` |
| `pnlKpiComponents` | `VBox` |
| `lblTotalComponents` | `Label` |
| `pnlKpiUnits` | `VBox` |
| `lblTotalUnits` | `Label` |
| `pnlKpiPending` | `VBox` |
| `lblPendingRequests` | `Label` |
| `pnlKpiLowStock` | `VBox` |
| `lblLowStockCount` | `Label` |
| `pnlMiddleRow` | `HBox` |
| `pnlStockDistribution` | `VBox` |
| `lblTotalLabs` | `Label` |
| `containerChartArea` | `HBox` |
| `pnlChartYAxis` | `GridPane` |
| `containerChartBars` | `HBox` |
| `pnlNeedsAttention` | `VBox` |
| `lblPendingBadge` | `Label` |
| `containerAttentionList` | `VBox` |
| `lblReqId1` / `lblReqId2` / `lblReqId3` | `Label` |
| `lblReqType1` / `lblReqType2` / `lblReqType3` | `Label` |
| `lblReqMeta1` / `lblReqMeta2` / `lblReqMeta3` | `Label` |
| `btnOpenRequest1` / `btnOpenRequest2` / `btnOpenRequest3` | `Button` |
| `btnReviewAllRequests` | `Button` |
| `splitBottom` | `SplitPane` |
| `pnlRecentMovements` | `VBox` |
| `btnViewAllMovements` | `Button` |
| `tblRecentMovements` | `TableView<StockMovement>` |
| `colMovId` / `colMovType` / `colRoute` | `TableColumn<StockMovement, String>` |
| `colUnits` | `TableColumn<StockMovement, Number>` |
| `colMovStatusBadge` | `TableColumn<StockMovement, String>` |
| `pnlLowStockWatchlist` | `VBox` |
| `lblLowStockRoom` | `Label` |
| `tblLowStockWatchlist` | `TableView<RoomInventory>` |
| `colCode` / `colName` / `colRoom` | `TableColumn<RoomInventory, String>` |
| `colQuantity` / `colMinThreshold` | `TableColumn<RoomInventory, Number>` |
| `colStatusBadge` | `TableColumn<RoomInventory, String>` |
| `colAction` | `TableColumn<RoomInventory, Void>` |

onAction στο FXML: **κανένα**. Προτεινόμενα: `btnNewRequest → #onNewRequest`, `btnOpenRequest1..3 → #onOpenRequest`,
`btnReviewAllRequests → #onReviewAllRequests`, `btnViewAllMovements → #onViewAllMovements`,
`btnOpenRoomInventory → #onOpenRoomInventory` (κουμπιά μέσα σε `colAction`: δημιουργούνται από cell factory).

---

## 3. `RoomInventory.fxml` → `RoomInventoryController`

Δεν δηλώνεται controller · Root: `VBox containerRoomInventory`

| fx:id | Τύπος |
|---|---|
| `containerRoomInventory` | `VBox` |
| `pnlPageHeader` | `HBox` |
| `lblPageTitle` / `lblPageSubtitle` | `Label` |
| `btnExportCSV` | `Button` |
| `pnlKpiRow` | `HBox` |
| `pnlKpiTypes` / `pnlKpiUnits` / `pnlKpiLow` / `pnlKpiOut` | `VBox` |
| `lblComponentTypes` / `lblUnitsInRoom` / `lblLowStockItems` / `lblOutOfStockItems` | `Label` |
| `pnlFilterBar` | `VBox` |
| `pnlFilterRow` / `pnlFilterMeta` | `HBox` |
| `cmbSelectRoom` / `cmbCategory` | `ComboBox<String>` |
| `txtSearch` | `TextField` |
| `chkLowStockOnly` | `CheckBox` |
| `lblRoomResponsible` | `Label` |
| `pnlInventoryTable` | `VBox` |
| `tblRoomInventory` | `TableView<RoomInventory>` |
| `colCode` / `colName` / `colTechSpecs` / `colCategory` | `TableColumn<RoomInventory, String>` |
| `colQuantity` / `colMinThreshold` | `TableColumn<RoomInventory, Number>` |
| `colStatus` | `TableColumn<RoomInventory, String>` |
| `colActions` | `TableColumn<RoomInventory, Void>` |
| `pnlPagination` | `HBox` |
| `lblShowingRange` | `Label` |
| `btnPagerPrev` / `btnPage1` / `btnPage2` / `btnPageLast` / `btnPagerNext` | `Button` |

onAction στο FXML: **κανένα**. Προτεινόμενα: `btnExportCSV → #onExportInventory`,
`btnPagerPrev → #onPreviousPage`, `btnPage1/2/Last → #onPage`, `btnPagerNext → #onNextPage`,
`btnExecuteSearch` δεν υπάρχει εδώ· τα per-row «Reserve / Record Destruction / Request Supply» είναι cell buttons.

---

## 4. `ComponentCatalog.fxml` → `ComponentCatalogController`

Δεν δηλώνεται controller · Root: `VBox containerComponentCatalog`

| fx:id | Τύπος |
|---|---|
| `containerComponentCatalog` | `VBox` |
| `pnlPageHeader` / `pnlSearchRow` / `pnlFilterChips` | `HBox` |
| `lblPageTitle` / `lblPageSubtitle` | `Label` |
| `btnExportCatalog` | `Button` |
| `txtCatalogSearch` | `TextField` |
| `cmbCategoryFilter` / `cmbAvailability` | `ComboBox<String>` |
| `btnChipAll` / `btnChipPassive` / `btnChipICs` / `btnChipBoards` / `btnChipDiscrete` / `btnChipConnectors` / `btnChipMore` | `Button` |
| `lblMasterRecords` | `Label` |
| `splitCatalog` | `SplitPane` |
| `pnlCatalogTable` | `VBox` |
| `tblComponentCatalog` | `TableView<Component>` |
| `colCode` / `colName` / `colTechSpecs` / `colCategory` / `colPackage` | `TableColumn<Component, String>` |
| `colLabsWithStock` / `colTotalStock` | `TableColumn<Component, Number>` |
| `pnlTableFooter` | `HBox` |
| `lblShowingRange` / `lblPageIndicator` | `Label` |
| `btnPrevPage` / `btnNextPage` | `Button` |
| `pnlComponentDetail` / `pnlDetailHeader` | `VBox` |
| `lblDetailName` / `lblDetailCode` / `lblDetailCategory` | `Label` |
| `txtDetailDescription` | `TextArea` |
| `pnlSpecifications` | `VBox` |
| `grdSpecifications` | `GridPane` |
| `lblSpecResistance` / `lblSpecRatedPower` / `lblSpecTolerance` / `lblSpecPackage` | `Label` |
| `lnkDatasheet` | `Hyperlink` |
| `pnlStockByRoom` | `VBox` |
| `lblStockTotal` | `Label` |
| `tblStockByRoom` | `TableView<RoomStock>` |
| `colRoomName` | `TableColumn<RoomStock, String>` |
| `colQuantity` / `colThreshold` | `TableColumn<RoomStock, Number>` |
| `btnOpenInRoomInventory` | `Button` |

onAction στο FXML: **κανένα**. Προτεινόμενα: `btnExportCatalog → #onExportCatalog`, `btnChip* → #onCategoryChip`,
`btnPrevPage/btnNextPage → #onPreviousPage/#onNextPage`, `lnkDatasheet → #onOpenDatasheet`,
`btnOpenInRoomInventory → #onOpenRoomInventory`, `tblComponentCatalog` selection → `#onComponentSelected` (listener).

---

## 5. `RequestsMovements.fxml` → `RequestsMovementsController`

Δεν δηλώνεται controller · Root: `VBox containerRequestsMovements`

| fx:id | Τύπος |
|---|---|
| `containerRequestsMovements` | `VBox` |
| `pnlPageHeader` / `pnlTabBar` / `pnlListToolbar` | `HBox` |
| `lblPageTitle` / `lblPageSubtitle` | `Label` |
| `btnNewRequest` | `Button` |
| `btnTabAll` / `btnTabIncoming` / `btnTabSent` / `btnTabShortage` | `Button` |
| `lblRequestCount` / `lblScopePeriod` | `Label` |
| `cmbStatusFilter` | `ComboBox<String>` |
| `btnExportRequests` | `Button` |
| `splitRequests` | `SplitPane` |
| `pnlRequestList` | `VBox` |
| `tblRequests` | `TableView<ReportRequest>` |
| `colReqId` / `colActionType` / `colRequester` / `colRecipient` / `colSourceRoom` / `colTargetRoom` | `TableColumn<ReportRequest, String>` |
| `colCreatedAt` | `TableColumn<ReportRequest, LocalDateTime>` |
| `colStatus` | `TableColumn<ReportRequest, String>` |
| `pnlListFooter` | `HBox` |
| `lblShowingRange` / `lblPageIndicator` | `Label` |
| `btnPrevPage` / `btnNextPage` | `Button` |
| `pnlRequestDetail` | `VBox` |
| `pnlRequestHeader` / `pnlRequestBody` / `pnlRequestActions` | `HBox` |
| `lblRequestId` / `lblRequestStatus` / `lblRequestType` / `lblSubmittedAt` | `Label` |
| `pnlJustification` / `pnlLineItems` | `VBox` |
| `lblJustification` / `lblRequestedBy` / `lblResponsible` / `lblSourceStock` | `Label` |
| `tblRequestItems` | `TableView<RequestItem>` |
| `colItemCode` / `colItemName` | `TableColumn<RequestItem, String>` |
| `colReqQuantity` / `colAvailableStock` | `TableColumn<RequestItem, Number>` |
| `lblReviewerRole` / `lblReviewNote` | `Label` |
| `btnReject` / `btnApprove` | `Button` |

onAction στο FXML: **κανένα**. Προτεινόμενα: `btnNewRequest → #onNewRequest`,
`btnTab* → #onSelectTab`, `btnExportRequests → #onExportRequests`, `btnPrevPage/btnNextPage → #onPreviousPage/#onNextPage`,
`btnReject → #onRejectRequest`, `btnApprove → #onApproveRequest`, `tblRequests` selection → `#onRequestSelected`.

---

## 6. `CreateRequestMovement.fxml` → `CreateRequestMovementController`

Δεν δηλώνεται controller · Root: `VBox pnlCreateRequest` (modal dialog)

| fx:id | Τύπος |
|---|---|
| `pnlCreateRequest` | `VBox` |
| `pnlModalHeader` / `pnlModalFooter` / `pnlLineItemInput` | `HBox` |
| `lblModalTitle` / `lblModalSubtitle` | `Label` |
| `btnCloseModal` | `Button` |
| `pnlModalBody` | `VBox` |
| `grdRequestForm` | `GridPane` |
| `cmbActionType` / `cmbSourceRoom` / `cmbTargetRoom` / `cmbSelectComponent` | `ComboBox<String>` |
| `txtRecipient` / `txtItemQuantity` | `TextField` |
| `txtNotes` | `TextArea` |
| `pnlLineItemsBox` | `VBox` |
| `lblItemsAdded` / `lblTotalUnits` | `Label` |
| `btnAddLineItem` | `Button` |
| `tblModalLineItems` | `TableView<RequestItem>` |
| `colModalCode` / `colModalName` | `TableColumn<RequestItem, String>` |
| `colModalQty` | `TableColumn<RequestItem, Number>` |
| `colModalRemove` | `TableColumn<RequestItem, Void>` |
| `btnCancelModal` / `btnSubmitModal` | `Button` |

onAction στο FXML: **κανένα**. Προτεινόμενα: `btnCloseModal → #onCloseModal`, `btnAddLineItem → #onAddLineItem`,
`btnCancelModal → #onCancel`, `btnSubmitModal → #onSubmitRequest` (τα ✕ της `colModalRemove` είναι cell buttons).

---

## 7. `DynSearchReports.fxml` → `DynSearchReportsController`

Δεν δηλώνεται controller · Root: `VBox containerDynSearch`

| fx:id | Τύπος |
|---|---|
| `containerDynSearch` | `VBox` |
| `pnlPageHeader` / `pnlWorkspace` | `HBox` |
| `lblPageTitle` / `lblPageSubtitle` | `Label` |
| `btnSaveQuery` | `Button` |
| `pnlFilterBuilder` / `pnlFilterHeader` / `pnlFilterBody` | `VBox` |
| `dpFrom` / `dpTo` | `DatePicker` |
| `cmbSearchRoom` / `cmbSearchCategory` / `cmbSearchAction` / `cmbSearchStatus` | `ComboBox<String>` |
| `btnExecuteSearch` / `btnResetFilters` | `Button` |
| `pnlResultsColumn` | `VBox` |
| `pnlAnalyticsRow` | `HBox` |
| `pnlTransfersCard` / `pnlDestructionCard` / `pnlApprovedCard` | `VBox` |
| `lblTotalTransfers` / `lblDestructionValue` / `lblApprovedMovements` | `Label` |
| `pnlQueryResults` | `VBox` |
| `pnlResultsHeader` / `pnlResultsMeta` / `pnlResultsFooter` | `HBox` |
| `lblResultsSubtitle` / `lblAppliedFilters` / `lblSortOrder` / `lblShowingRange` / `lblPageIndicator` | `Label` |
| `btnExportCSV` / `btnPrevPage` / `btnNextPage` | `Button` |
| `tblSearchResults` | `TableView<CustomQueryResult>` |
| `colRecordId` / `colComponentCode` / `colActionType` / `colRoomRoute` / `colStatus` | `TableColumn<CustomQueryResult, String>` |
| `colDate` | `TableColumn<CustomQueryResult, LocalDate>` |
| `colQuantity` | `TableColumn<CustomQueryResult, Number>` |

onAction στο FXML: **κανένα**. Προτεινόμενα: `btnExecuteSearch → #onExecuteSearch`, `btnResetFilters → #onResetFilters`,
`btnSaveQuery → #onSaveQuery`, `btnExportCSV → #onExportCsv`, `btnPrevPage/btnNextPage → #onPreviousPage/#onNextPage`.

---

## 8. `SystemAuditLog.fxml` → `SystemAuditLogController`

Δεν δηλώνεται controller · Root: `VBox containerAuditLog`

| fx:id | Τύπος |
|---|---|
| `containerAuditLog` | `VBox` |
| `pnlPageHeader` / `pnlReadOnlyBanner` / `pnlFilterRow` / `pnlLogFooter` | `HBox` |
| `lblPageTitle` / `lblPageSubtitle` | `Label` |
| `btnExportAuditLog` | `Button` |
| `lblBannerTitle` / `lblBannerNote` / `lblAppendOnlyTag` | `Label` |
| `cmbLogDateRange` / `cmbLogActor` / `cmbLogActionFilter` | `ComboBox<String>` |
| `txtLogSearch` | `TextField` |
| `pnlLogTable` | `VBox` |
| `tblAuditLog` | `TableView<SystemLog>` |
| `colLogId` / `colActor` / `colResponsible` / `colActionType` / `colStatusTransition` / `colDetails` | `TableColumn<SystemLog, String>` |
| `colTimestamp` | `TableColumn<SystemLog, LocalDateTime>` |
| `lblShowingRange` / `lblSortHint` / `lblPageIndicator` | `Label` |
| `btnPrevPage` / `btnNextPage` | `Button` |

onAction στο FXML: **κανένα**. Προτεινόμενα: `btnExportAuditLog → #onExportAuditLog`,
`btnPrevPage/btnNextPage → #onPreviousPage/#onNextPage` (view μόνο για ανάγνωση — καμία εγγραφή).

---

## 9. `SignIn.fxml` → `SignInController`

Δεν δηλώνεται controller · Root: `StackPane scrSignIn`

| fx:id | Τύπος |
|---|---|
| `scrSignIn` | `StackPane` |
| `pnlSignInPage` / `pnlSignInBody` / `pnlLoginCard` / `pnlLoginHeader` | `VBox` |
| `pnlTopBar` / `pnlRolePresets` / `pnlBottomBar` | `HBox` |
| `lblBrandWordmark` / `lblBrandTagline` / `lblDepartment` | `Label` |
| `lblLoginTitle` / `lblLoginSubtitle` | `Label` |
| `txtUsername` | `TextField` |
| `txtPassword` | `PasswordField` |
| `cmbRole` | `ComboBox<String>` |
| `lnkForgotPassword` | `Hyperlink` |
| `lblErrorMessage` / `lblNeedAccess` / `lblRoleHint` / `lblAppVersion` | `Label` |
| `btnSignIn` | `Button` (default button) |
| `btnRoleProfessor` / `btnRoleLabManager` / `btnRoleAdmin` | `Button` |

onAction στο FXML: **κανένα**. Προτεινόμενα: `btnSignIn → #onSignIn` (ή `defaultButton` + `setOnAction`),
`lnkForgotPassword → #onForgotPassword`, `btnRoleProfessor/btnRoleLabManager/btnRoleAdmin → #onRolePreset`.

---

## Παρατηρήσεις για την υλοποίηση

1. **Διπλά `fx:id` ανάμεσα σε views** (π.χ. `lblPageTitle`, `colCode`) είναι σκόπιμα: κάθε FXML έχει δικό του
   controller, άρα δεν υπάρχει σύγκρουση.
2. **View-only FXML**: `Dashboard`, `RoomInventory`, … δεν έχουν controller δηλωμένο· μπορούν να φορτωθούν και
   standalone (π.χ. σε Scene Builder ή test harness) χωρίς `LoadException`.
3. **Cell buttons** (`colAction`, `colActions`, `colModalRemove`, `colStatusBadge`, `colActionType`) δεν έχουν
   `fx:id` — κατασκευάζονται από `cellFactory` στον controller με τις κλάσεις του `styles.css`
   (`badge*`, `btn-table-action*`, `btn-remove`, `cell-code`).
4. **Pagination**: τα `btnPagerPrev/btnPagerNext` (view 02) και `btnPrevPage/btnNextPage` (views 03, 04, 06, 07)
   είναι διαφορετικά ids σε διαφορετικά FXML — ο controller κάθε view χειρίζεται τα δικά του.
5. **MainLayout**: το `contentArea` είναι κενό `StackPane`· η αρχική προβολή (Dashboard) και το `active`
   nav state ορίζονται στο `initialize()`.
