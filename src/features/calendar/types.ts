export type Occasion = 'christmas' | 'birthday' | 'anniversary' | 'valentines'

export interface Calendar {
  id: string
  title: string
  occasion: Occasion
  builderUid: string
  recipientUid: string
}

export interface CalendarDay {
  id: string
  number: number
  unlockAt: Date
}
