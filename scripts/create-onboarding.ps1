param(
    [string]$BaseUrl = "http://localhost:8081",
    [string]$CustomerName = "Test Hotel",
    [string]$VendorName = "Oracle PMS",
    [string]$UserId = "user-1",
    [string]$GoLiveDate = (Get-Date -Format "yyyy-MM-01"),
    [string]$Description = ""
)

$body = @{
    customerName   = $CustomerName
    vendorName     = $VendorName
    assignedUserId = $UserId
    goLiveDate     = $GoLiveDate
}

if ($Description) {
    $body.description = $Description
}

$jsonBody = $body | ConvertTo-Json

try {
    $response = Invoke-RestMethod -Uri "$BaseUrl/api/v1/onboardings" `
        -Method Post `
        -Body $jsonBody `
        -ContentType "application/json"

    Write-Host "Onboarding created successfully!" -ForegroundColor Green
    Write-Host "Onboarding ID : $($response.data.onboardingId)"
    Write-Host "Status        : $($response.data.status)"
    Write-Host "Created At    : $($response.data.createdAt)"
} catch {
    Write-Host "Failed to create onboarding:" -ForegroundColor Red
    Write-Host $_.Exception.Message -ForegroundColor Red
}
