import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { ApiService } from '../api.service';
import {
  Account,
  ExchangeRate,
  StandingOrder,
  StatementEntry,
} from '../models';

type DashboardTab = 'transfer' | 'fx' | 'standing';

@Component({
  selector: 'app-dashboard',
  imports: [FormsModule],
  templateUrl: './dashboard.html',
  styleUrl: './dashboard.css',
})
export class Dashboard implements OnInit {
  private api = inject(ApiService);
  private router = inject(Router);

  customer = this.api.customer;

  accounts = signal<Account[]>([]);
  entries = signal<StatementEntry[]>([]);
  orders = signal<StandingOrder[]>([]);
  rates = signal<ExchangeRate[]>([]);

  selectedIban = signal<string>('');
  activeTab = signal<DashboardTab>('transfer');

  loading = signal(true);
  actionLoading = signal(false);
  error = signal<string | null>(null);
  success = signal<string | null>(null);

  // Transfer form
  transferSourceIban = '';
  transferDestinationIban = '';
  transferAmount: number | null = null;
  transferDescription = '';

  // FX form
  fxSourceIban = '';
  fxDestinationIban = '';
  fxAmount: number | null = null;
  fxDescription = '';

  // Standing-order form
  standingSourceIban = '';
  standingDestinationIban = '';
  standingAmount: number | null = null;
  standingDescription = '';
  standingDayOfMonth = 1;

  ngOnInit(): void {
    this.loadAll();
  }

  loadAll(): void {
    this.loading.set(true);
    this.error.set(null);

    this.api.accounts().subscribe({
      next: accounts => {
        this.accounts.set(accounts);
        this.initializeForms(accounts);

        const currentSelection = this.selectedIban();
        const selectedStillExists = accounts.some(
          account => account.iban === currentSelection,
        );

        if (!selectedStillExists && accounts.length > 0) {
          this.selectedIban.set(accounts[0].iban);
        }

        if (this.selectedIban()) {
          this.loadStatement(this.selectedIban());
        }

        this.loading.set(false);
      },
      error: err => {
        this.loading.set(false);
        this.error.set(this.errorMessage(err));
      },
    });

    this.loadStandingOrders();
    this.loadRates();
  }

  private initializeForms(accounts: Account[]): void {
    if (accounts.length === 0) {
      return;
    }

    const chfAccount = accounts.find(account => account.currency === 'CHF');
    const eurAccount = accounts.find(account => account.currency === 'EUR');
    const firstAccount = accounts[0];

    if (!this.transferSourceIban) {
      this.transferSourceIban = (chfAccount ?? firstAccount).iban;
    }

    if (!this.fxSourceIban) {
      this.fxSourceIban = (chfAccount ?? firstAccount).iban;
    }

    if (!this.fxDestinationIban) {
      this.fxDestinationIban = (eurAccount ?? accounts[1] ?? firstAccount).iban;
    }

    if (!this.standingSourceIban) {
      this.standingSourceIban = (chfAccount ?? firstAccount).iban;
    }
  }

  selectedAccount(): Account | undefined {
    return this.accounts().find(
      account => account.iban === this.selectedIban(),
    );
  }

  selectAccount(iban: string): void {
    this.selectedIban.set(iban);
    this.loadStatement(iban);
  }

  loadStatement(iban: string): void {
    this.api.statement(iban).subscribe({
      next: page => this.entries.set(page.content),
      error: err => this.error.set(this.errorMessage(err)),
    });
  }

  loadStandingOrders(): void {
    this.api.standingOrders().subscribe({
      next: orders => this.orders.set(orders),
      error: err => this.error.set(this.errorMessage(err)),
    });
  }

  loadRates(): void {
    this.api.rates().subscribe({
      next: rates => this.rates.set(rates),
      error: () => {
        // Rates are useful for the FX preview, but the dashboard
        // must remain usable if this secondary request fails.
      },
    });
  }

  setTab(tab: DashboardTab): void {
    this.activeTab.set(tab);
    this.error.set(null);
    this.success.set(null);
  }

  submitTransfer(): void {
    if (!this.transferSourceIban || !this.transferDestinationIban.trim()) {
      this.error.set('Choose the source account and enter the destination IBAN.');
      return;
    }

    if (!this.transferAmount || this.transferAmount <= 0) {
      this.error.set('Enter an amount greater than zero.');
      return;
    }

    this.beginAction();

    this.api.transfer(
      this.transferSourceIban,
      this.transferDestinationIban.trim(),
      this.transferAmount,
      this.transferDescription.trim(),
    ).subscribe({
      next: transfer => {
        this.finishAction(
          `Transfer completed: ${this.formatMoney(
            transfer.amount,
            transfer.currency,
          )}.`,
        );
        this.transferAmount = null;
        this.transferDescription = '';
        this.refreshAfterMovement(this.transferSourceIban);
      },
      error: err => this.failAction(err),
    });
  }

  submitFx(): void {
    if (!this.fxSourceIban || !this.fxDestinationIban) {
      this.error.set('Choose both accounts for the conversion.');
      return;
    }

    if (this.fxSourceIban === this.fxDestinationIban) {
      this.error.set('Choose two different accounts.');
      return;
    }

    if (!this.fxAmount || this.fxAmount <= 0) {
      this.error.set('Enter an amount greater than zero.');
      return;
    }

    this.beginAction();

    this.api.convert(
      this.fxSourceIban,
      this.fxDestinationIban,
      this.fxAmount,
      this.fxDescription.trim(),
    ).subscribe({
      next: transfer => {
        const converted = transfer.convertedAmount ?? 0;
        const destinationCurrency =
          transfer.destinationCurrency ?? transfer.currency;
        const fee = transfer.feeAmount ?? 0;

        this.finishAction(
          `Conversion completed: you received ${this.formatMoney(
            converted,
            destinationCurrency,
          )}. Fee: ${this.formatMoney(fee, transfer.currency)}.`,
        );

        this.fxAmount = null;
        this.fxDescription = '';
        this.refreshAfterMovement(this.fxSourceIban);
      },
      error: err => this.failAction(err),
    });
  }

  createStandingOrder(): void {
    if (!this.standingSourceIban || !this.standingDestinationIban.trim()) {
      this.error.set('Choose the source account and enter the destination IBAN.');
      return;
    }

    if (!this.standingAmount || this.standingAmount <= 0) {
      this.error.set('Enter an amount greater than zero.');
      return;
    }

    if (this.standingDayOfMonth < 1 || this.standingDayOfMonth > 28) {
      this.error.set('The execution day must be between 1 and 28.');
      return;
    }

    this.beginAction();

    this.api.createStandingOrder(
      this.standingSourceIban,
      this.standingDestinationIban.trim(),
      this.standingAmount,
      this.standingDescription.trim(),
      this.standingDayOfMonth,
    ).subscribe({
      next: order => {
        this.finishAction(
          `Standing order created. Next execution: ${this.formatDateOnly(
            order.nextExecutionDate,
          )}.`,
        );
        this.standingAmount = null;
        this.standingDescription = '';
        this.loadStandingOrders();
      },
      error: err => this.failAction(err),
    });
  }

  cancelStandingOrder(order: StandingOrder): void {
    this.beginAction();

    this.api.cancelStandingOrder(order.id).subscribe({
      next: () => {
        this.finishAction('Standing order cancelled.');
        this.loadStandingOrders();
      },
      error: err => this.failAction(err),
    });
  }

  downloadCsv(): void {
    const iban = this.selectedIban();

    if (!iban) {
      return;
    }

    this.api.statementCsv(iban).subscribe({
      next: blob => {
        const url = URL.createObjectURL(blob);
        const link = document.createElement('a');
        link.href = url;
        link.download = `statement-${iban}.csv`;
        link.click();
        URL.revokeObjectURL(url);
      },
      error: err => this.error.set(this.errorMessage(err)),
    });
  }

  logout(): void {
    this.api.logout();
    this.router.navigate(['/login']);
  }

  fxSourceAccount(): Account | undefined {
    return this.accounts().find(
      account => account.iban === this.fxSourceIban,
    );
  }

  fxDestinationAccount(): Account | undefined {
    return this.accounts().find(
      account => account.iban === this.fxDestinationIban,
    );
  }

  currentRate(): number | null {
    const source = this.fxSourceAccount();
    const destination = this.fxDestinationAccount();

    if (!source || !destination) {
      return null;
    }

    const rate = this.rates().find(
      item =>
        item.baseCurrency === source.currency &&
        item.quoteCurrency === destination.currency,
    );

    return rate?.rate ?? null;
  }

  fxFee(): number {
    if (!this.fxAmount || this.fxAmount <= 0) {
      return 0;
    }

    return Math.round(this.fxAmount * 0.005 * 100) / 100;
  }

  fxConvertedAmount(): number {
    const rate = this.currentRate();

    if (!this.fxAmount || this.fxAmount <= 0 || rate === null) {
      return 0;
    }

    return Math.round(this.fxAmount * rate * 100) / 100;
  }

  formatMoney(amount: number, currency: string): string {
    return new Intl.NumberFormat('de-CH', {
      style: 'currency',
      currency,
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
    }).format(amount);
  }

  formatDate(value: string): string {
    return new Intl.DateTimeFormat('en-GB', {
      day: '2-digit',
      month: 'short',
      year: 'numeric',
      hour: '2-digit',
      minute: '2-digit',
    }).format(new Date(value));
  }

  formatDateOnly(value: string): string {
    return new Intl.DateTimeFormat('en-GB', {
      day: '2-digit',
      month: 'long',
      year: 'numeric',
    }).format(new Date(`${value}T12:00:00`));
  }

  accountLabel(account: Account): string {
    const type = account.type === 'CURRENT' ? 'Current' : 'Savings';
    return `${account.currency} ${type} · ${account.formattedIban}`;
  }

  transferTypeLabel(type: string): string {
    switch (type) {
      case 'DEPOSIT':
        return 'Deposit';
      case 'WITHDRAWAL':
        return 'Withdrawal';
      case 'TRANSFER':
        return 'Transfer';
      case 'FX_TRANSFER':
        return 'Currency conversion';
      case 'INTEREST':
        return 'Savings interest';
      default:
        return type;
    }
  }

  private refreshAfterMovement(sourceIban: string): void {
    this.selectedIban.set(sourceIban);
    this.loadAll();
  }

  private beginAction(): void {
    this.actionLoading.set(true);
    this.error.set(null);
    this.success.set(null);
  }

  private finishAction(message: string): void {
    this.actionLoading.set(false);
    this.success.set(message);
  }

  private failAction(err: unknown): void {
    this.actionLoading.set(false);
    this.error.set(this.errorMessage(err));
  }

  private errorMessage(err: any): string {
    const code = err?.error?.code as string | undefined;
    const backendMessage = err?.error?.message as string | undefined;

    switch (code) {
      case 'INSUFFICIENT_FUNDS':
        return 'There is not enough money in the selected account.';
      case 'DAILY_LIMIT_EXCEEDED':
        return 'This payment would exceed the daily limit.';
      case 'ACCOUNT_FROZEN':
        return 'This account is frozen and cannot send money.';
      case 'ACCOUNT_CLOSED':
        return 'This account is closed.';
      case 'ACCOUNT_NOT_FOUND':
        return 'The destination account could not be found. Check the IBAN.';
      case 'CURRENCY_MISMATCH':
        return 'The accounts use different currencies. Use currency conversion instead.';
      case 'SAME_CURRENCY':
        return 'These accounts use the same currency. Use a normal transfer instead.';
      case 'SAME_ACCOUNT_TRANSFER':
        return 'Source and destination must be different accounts.';
      case 'FRAUD_REVIEW_REQUIRED':
        return 'For your protection, this amount requires manual review.';
      case 'FRAUD_VELOCITY_LIMIT':
        return 'Too many payments were made in a short time. Please wait and try again.';
      case 'VALIDATION_FAILED':
        return 'Check the entered data and try again.';
      default:
        return backendMessage
          ?? 'Something went wrong. The bank may still be waking up; please try again.';
    }
  }
}
